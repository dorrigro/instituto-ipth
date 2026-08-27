@echo off
set "JAVA_HOME=C:\Program Files\Java\jdk-26.0.1"
set "MAVEN=%~dp0.tools\apache-maven-3.9.11\bin\mvn.cmd"
if exist "%MAVEN%" (
  "%MAVEN%" -f "%~dp0pom.xml" %*
) else (
  echo Maven local nao encontrado. Use o README.
  exit /b 1
)
