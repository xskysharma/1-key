# Take pictures of each section inside the debug app, then restore the old keyboard.
# Each step is "name: action; action", where an action is tap X Y (in dp from the
# keyboard's top left), hold X Y, swipe X Y X2 Y2, wait MS, text WORDS (with %s for spaces),
# type WORDS (taps the letter keys, _ for Space) read (prints what the fields hold)
# or copy (selects and copies everything in the field).
param([string[]]$Steps, [string]$Adb = 'adb', [string]$Shots = '.', [string]$Field = 'Message', [string[]]$Extra = @())
$app = 'com.onewave.onekey.dev'
$ime = "$app/com.onewave.onekey.ime.OneKeyService"
$before = (& $Adb shell settings get secure default_input_method).Trim()
function Get-Top { [int]((& $Adb shell dumpsys window InputMethod | Select-String 'touchable region=SkRegion\(\(\d+,(\d+),' | Select-Object -First 1).Matches[0].Groups[1].Value) }
function Assert-Ready {
    if ((& $Adb shell settings get secure default_input_method).Trim() -ne $ime) { throw 'Stopped: 1-key is not the active keyboard.' }
    if ("$(& $Adb shell dumpsys window | Select-String 'mCurrentFocus' | Select-Object -Last 1)" -notmatch [regex]::Escape($app)) { throw 'Stopped: another app is in front.' }
}
try {
    & $Adb logcat -b crash -c
    & $Adb shell ime enable $ime | Out-Null
    & $Adb shell ime set $ime | Out-Null
    & $Adb shell am start -W --activity-clear-task -n "$app/com.onewave.onekey.TestActivity" @Extra | Out-Null
    Start-Sleep 2
    # Installing or stopping the app also stops the keyboard, so ask for it again as a person would.
    foreach ($try in 1..3) {
        if ("$(& $Adb shell dumpsys input_method | Select-String 'mInputShown=')" -match 'mInputShown=true') { break }
        "keyboard was not open, tapping the field (try $try)"
        & $Adb shell uiautomator dump /data/local/tmp/ok.xml | Out-Null
        $m = [regex]::Match("$(& $Adb shell cat /data/local/tmp/ok.xml)", 'class="android.widget.EditText"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"')
        if ($m.Success) { & $Adb shell input tap (([int]$m.Groups[1].Value + [int]$m.Groups[3].Value) / 2) (([int]$m.Groups[2].Value + [int]$m.Groups[4].Value) / 2) }
        Start-Sleep -Milliseconds 1200
    }
    $d = [int]((& $Adb shell wm density | Select-Object -Last 1) -replace '.*: ') / 160
    $top = Get-Top
    $bar = 48
    $key = ([int]((& $Adb shell wm size | Select-Object -Last 1) -replace '.*: ' -split 'x')[0] / $d - 6) / 10
    foreach ($step in $Steps) {
        $name, $actions = $step -split ':', 2
        Assert-Ready
        foreach ($a in ($actions -split ';' | ForEach-Object Trim | Where-Object { $_ })) {
            $w = $a -split '\s+'
            $p = if ($w[0] -notin 'text', 'type', 'read') { $w | Select-Object -Skip 1 | ForEach-Object { [double]$_ } }
            switch ($w[0]) {
                'tap' { & $Adb shell input tap ([int]($p[0] * $d)) ([int]($top + $p[1] * $d)) }
                'hold' { & $Adb shell input swipe ([int]($p[0] * $d)) ([int]($top + $p[1] * $d)) ([int]($p[0] * $d)) ([int]($top + $p[1] * $d)) 700 }
                'swipe' { & $Adb shell input swipe ([int]($p[0] * $d)) ([int]($top + $p[1] * $d)) ([int]($p[2] * $d)) ([int]($top + $p[3] * $d)) 300 }
                'text' { & $Adb shell input text ($w[1]) }
                'type' {
                    # Letter rows end 216 dp above the bottom edge of the keyboard's four rows.
                    $rows = @('qwertyuiop', 0.5, 0.5), @('asdfghjkl', 1, 1.5), @('zxcvbnm', 2, 2.5)
                    $taps = foreach ($c in ($a.Substring(5).ToCharArray())) {
                        $x = 200; $y = 3.5
                        foreach ($r in $rows) { $i = $r[0].IndexOf($c); if ($i -ge 0) { $x = 3 + $key * ($i + $r[1]); $y = $r[2] } }
                        "input tap $([int]($x * $d)) $([int]($top + ($bar + 54 * $y) * $d))"
                    }
                    & $Adb shell ($taps -join '; ')
                }
                'bar' { $bar = $p[0] }
                'read' {
                    Start-Sleep -Milliseconds 600
                    & $Adb shell uiautomator dump /data/local/tmp/ok.xml | Out-Null
                    "   $($name.Trim()) reads: " + (([xml](& $Adb shell cat /data/local/tmp/ok.xml)).SelectNodes("//node[@class='android.widget.EditText']") | ForEach-Object { "[$($_.text)]" })
                }
                'copy' { Assert-Ready; & $Adb shell 'input keycombination 113 29; input keycombination 113 31' }
                'wait' { Start-Sleep -Milliseconds $p[0] }
                'top' { $top = Get-Top }
            }
        }
        Start-Sleep -Milliseconds 450
        & $Adb shell screencap -p /data/local/tmp/ok.png
        & $Adb pull /data/local/tmp/ok.png "$Shots\$($name.Trim()).png" | Out-Null
        "$($name.Trim()) done"
    }
    $crash = & $Adb logcat -b crash -d | Select-Object -First 25
    if ($crash) { 'CRASH'; $crash } else { 'no crash' }
} finally {
    & $Adb shell ime set $before | Out-Null
    & $Adb shell rm -f /data/local/tmp/ok.png /data/local/tmp/ok.xml
    "restored: $(& $Adb shell settings get secure default_input_method)"
}
