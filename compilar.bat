@echo off
cd /d "%~dp0"
if not exist lib\jocl-2.0.4.jar (
  echo ERRO: lib\jocl-2.0.4.jar nao encontrado.
  exit /b 1
)
if exist out rmdir /s /q out
javac -encoding UTF-8 -d out -cp lib\jocl-2.0.4.jar src\contagem\*.java || exit /b 1
echo Compilado em out\
