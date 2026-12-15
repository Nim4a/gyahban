#!/usr/bin/env bash
set -u
cd Z:/hermes/projects/gyahban
export JAVA_HOME="Z:/hermes/jdk17/jdk17.0.20_10"
export GRADLE_USER_HOME="Z:/hermes/gradle-home"
export ANDROID_HOME="Z:/hermes/android-sdk"
LOG="Z:/hermes/projects/gyahban/build2.log"
echo "=== gyahban build start $(date) ===" >> "$LOG"
"Z:/hermes/gradle-8.13/bin/gradle.bat" assembleDebug --no-daemon -I Z:/hermes/toolgram-src/init-mirrors.gradle >> "$LOG" 2>&1
echo "EXIT=$?" >> "$LOG"
tail -40 "$LOG"
