# Type on a connected phone inside the debug app only, and check the result.
# The keyboard that was active before is always restored.
param([string]$Adb = 'adb', [string]$Shots = '.')
$app = 'com.onewave.onekey.dev'
$ime = "$app/com.onewave.onekey.ime.OneKeyService"
$before = (& $Adb shell settings get secure default_input_method).Trim()
$fails = 0

function Get-Nodes { & $Adb shell uiautomator dump /data/local/tmp/ok.xml | Out-Null; [xml](& $Adb shell cat /data/local/tmp/ok.xml) }
function Get-Field($name) { (Get-Nodes).SelectSingleNode("//node[@content-desc='$name']") }
function Assert-Ready {
    $active = (& $Adb shell settings get secure default_input_method).Trim()
    if ($active -ne $ime) { throw "Stopped: $active is the active keyboard, not 1-key." }
    $focus = & $Adb shell dumpsys window | Select-String 'mCurrentFocus' | Select-Object -Last 1
    if ("$focus" -notmatch [regex]::Escape($app)) { throw "Stopped: another app is in front. $focus" }
}
function Save-Shot($name) {
    & $Adb shell screencap -p /data/local/tmp/ok.png
    & $Adb pull /data/local/tmp/ok.png "$Shots\$name.png" | Out-Null
}
function Test-Text($name, $wanted) {
    $got = (Get-Field $name).text
    $ok = $got -ceq $wanted
    if (-not $ok) { $script:fails++ }
    "$(if ($ok) { 'PASS' } else { 'FAIL' })  $name = '$got'$(if (-not $ok) { "  wanted '$wanted'" })"
}

try {
    & $Adb logcat -b crash -c
    & $Adb shell ime enable $ime | Out-Null
    & $Adb shell ime set $ime | Out-Null
    # Never force-stop the app: that also kills the keyboard, and Android then
    # hands the taps to a different one.
    & $Adb shell am start -W --activity-clear-task -n "$app/com.onewave.onekey.TestActivity" | Out-Null
    Start-Sleep 2
    Assert-Ready
    # Key positions follow the same rules as Board.place.
    $size = (& $Adb shell wm size | Select-Object -Last 1) -replace '.*: ' -split 'x'
    $d = [int]((& $Adb shell wm density | Select-Object -Last 1) -replace '.*: ') / 160
    $w = [int]$size[0]
    $frame = & $Adb shell dumpsys window InputMethod | Select-String 'touchable region=SkRegion\(\(\d+,(\d+),' | Select-Object -First 1
    if (-not $frame) { throw 'Stopped: the keyboard is not on screen.' }
    $top = [int]$frame.Matches[0].Groups[1].Value
    $key = ($w - 6 * $d) / 10
    $row = 54 * $d
    $y0 = $top + 48 * $d
    function Get-Point($c) {
        if ($c -eq ' ') { return @([int](3 * $d + $key * 5.5), [int]($y0 + $row * 3.5)) }
        $r = 0
        foreach ($line in @(@('qwertyuiop', 0.5), @('asdfghjkl', 1), @('zxcvbnm', 2))) {
            $i = $line[0].IndexOf($c)
            if ($i -ge 0) { return @([int](3 * $d + $key * ($i + $line[1])), [int]($y0 + $row * ($r + 0.5))) }
            $r++
        }
    }
    function Send-Text($text) {
        Assert-Ready
        $taps = foreach ($c in $text.ToCharArray()) { $p = Get-Point $c; "input tap $($p[0]) $($p[1])" }
        & $Adb shell ($taps -join '; ')
        Start-Sleep -Milliseconds 500
    }
    function Send-Glide($word) {
        Assert-Ready
        $steps = @(); $first = $true
        foreach ($c in $word.ToCharArray()) {
            $p = Get-Point $c
            if ($first) { $steps += "input motionevent DOWN $($p[0]) $($p[1])"; $first = $false }
            else {
                foreach ($k in 1..4) {
                    $steps += "input motionevent MOVE $([int]($last[0] + ($p[0] - $last[0]) * $k / 4)) $([int]($last[1] + ($p[1] - $last[1]) * $k / 4))"
                }
            }
            $last = $p
        }
        $steps += "input motionevent UP $($last[0]) $($last[1])"
        & $Adb shell ($steps -join '; ')
        Start-Sleep -Milliseconds 700
    }

    "keyboard top $top, key $([int]$key) px, density $d"
    Send-Text 'teh keybaord '
    Test-Text 'Message' 'The keyboard '
    Send-Text 'aap kaise'
    Save-Shot 'typing'
    Test-Text 'Message' 'The keyboard aap kaise'
    Send-Text ' '
    Send-Glide 'hello'
    Save-Shot 'glide'
    Test-Text 'Message' 'The keyboard aap kaise hello'
    $b = [regex]::Matches((Get-Field 'Password').bounds, '\d+').Value
    & $Adb shell input tap (([int]$b[0] + [int]$b[2]) / 2) (([int]$b[1] + [int]$b[3]) / 2)
    Start-Sleep 1
    Save-Shot 'password'
    $crash = & $Adb logcat -b crash -d | Select-String 'onekey' | Select-Object -First 5
    if ($crash) { $fails++; "FAIL  crashed:"; $crash } else { 'PASS  no crash' }
} finally {
    & $Adb shell ime set $before | Out-Null
    & $Adb shell rm -f /data/local/tmp/ok.png /data/local/tmp/ok.xml
    "restored: $(& $Adb shell settings get secure default_input_method)"
}
"failures: $fails"
