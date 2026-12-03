@echo off
cd /d "%~dp0"
chcp 65001 > nul
if not exist out\contagem\Main.class call compilar.bat || exit /b 1
set CP=out;lib\jocl-2.0.4.jar
if /i "%1"=="benchmark" (
  java -Dsun.stdout.encoding=UTF-8 -Xmx3g -cp "%CP%" contagem.Main
) else if /i "%1"=="resumo" (
  java -Dsun.stdout.encoding=UTF-8 -cp "%CP%" contagem.Resumo
) else if /i "%1"=="graficos" (
  java -Dsun.stdout.encoding=UTF-8 -cp "%CP%" contagem.Graficos %2
) else if "%~2"=="" (
  echo Uso:
  echo   executar.bat amostras\Dracula-165307.txt the   conta a palavra com os 3 metodos
  echo   executar.bat benchmark                         roda todos os testes e grava resultados\resultados.csv
  echo   executar.bat resumo                            gera resultados\resumo.csv
  echo   executar.bat graficos [--png]                  gera os graficos em graficos\
) else (
  java -Dsun.stdout.encoding=UTF-8 -cp "%CP%" contagem.Main %1 %2
)
