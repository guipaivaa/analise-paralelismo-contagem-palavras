#!/usr/bin/env sh
set -e
cd "$(dirname "$0")"
if [ ! -f out/contagem/Main.class ]; then
  javac -encoding UTF-8 -d out -cp lib/jocl-2.0.4.jar src/contagem/*.java
fi
CP="out:lib/jocl-2.0.4.jar"
case "$1" in
  benchmark) java -Xmx3g -cp "$CP" contagem.Main ;;
  resumo)    java -cp "$CP" contagem.Resumo ;;
  graficos)  java -cp "$CP" contagem.Graficos "$2" ;;
  "")        echo "Uso: ./executar.sh <arquivo.txt> <palavra> | benchmark | resumo | graficos [--png]" ;;
  *)         java -cp "$CP" contagem.Main "$1" "$2" ;;
esac
