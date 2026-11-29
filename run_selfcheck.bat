@echo off
setlocal
pushd "%~dp0" || exit /b 1

set "compiler=javac"
set "runtime=java"
if defined JAVA_HOME (
    set "compiler=%JAVA_HOME%\bin\javac.exe"
    set "runtime=%JAVA_HOME%\bin\java.exe"
)

if not exist out mkdir out
"%compiler%" -encoding UTF-8 -d out src\ru\edu\pr07\*.java
if errorlevel 1 (
    popd
    exit /b 1
)
"%runtime%" -cp out ru.edu.pr07.SelfCheck %*
set "result=%errorlevel%"
popd
exit /b %result%
