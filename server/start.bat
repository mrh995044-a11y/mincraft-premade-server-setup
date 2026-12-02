@echo off
REM ============================================================================
REM  CyberCraft - start.bat  (Windows)
REM  Purpur 1.21.11 | Aikar's Flags | 6.5 GB heap on an 8 GB / 2 vCore box
REM
REM  Put this file next to your purpur.jar and double-click it.
REM  Requires a 64-bit Java 21 JDK on PATH.
REM ============================================================================

cd /d "%~dp0"

if not exist "purpur.jar" (
  echo [CyberCraft] ERROR: purpur.jar not found in %cd%
  echo              Download Purpur 1.21.11 and save it as purpur.jar
  pause
  exit /b 1
)

java -Xms6500M -Xmx6500M ^
  -XX:+UseG1GC ^
  -XX:+ParallelRefProcEnabled ^
  -XX:MaxGCPauseMillis=200 ^
  -XX:+UnlockExperimentalVMOptions ^
  -XX:+DisableExplicitGC ^
  -XX:+AlwaysPreTouch ^
  -XX:G1NewSizePercent=30 ^
  -XX:G1MaxNewSizePercent=40 ^
  -XX:G1HeapRegionSize=8M ^
  -XX:G1ReservePercent=20 ^
  -XX:G1HeapWastePercent=5 ^
  -XX:G1MixedGCCountTarget=4 ^
  -XX:InitiatingHeapOccupancyPercent=15 ^
  -XX:G1MixedGCLiveThresholdPercent=90 ^
  -XX:G1RSetUpdatingPauseTimePercent=5 ^
  -XX:SurvivorRatio=32 ^
  -XX:+PerfDisableSharedMem ^
  -XX:MaxTenuringThreshold=1 ^
  -XX:ReservedCodeCacheSize=240M ^
  -XX:-UsePerfData ^
  -Dusing.aikars.flags=https://mcflags.emc.gs ^
  -Daikars.new.flags=true ^
  -Dfile.encoding=UTF-8 ^
  -jar purpur.jar --nogui

pause
