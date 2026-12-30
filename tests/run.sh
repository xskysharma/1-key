#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
java -m jdk.compiler/com.sun.tools.javac.Main -source 8 -target 8 -Xlint:-options -d "$tmp" updater/UpdateRules.java tests/UpdateRulesTest.java GifWriter.java tests/GifWriterTest.java KeyGrid.java TypingAssist.java Writing.java Phrasebook.java BlockLetters.java tests/ToolsTest.java tests/KeyGridTest.java tests/TypingAssistTest.java
java -cp "$tmp" com.onewave.onekey.service.KeyGridTest
java -cp "$tmp" com.onewave.onekey.service.TypingAssistTest
java -cp "$tmp" com.onewave.onekey.service.ToolsTest
java -cp "$tmp" GifWriterTest
java -cp "$tmp" com.onewave.onekey.updater.UpdateRulesTest
