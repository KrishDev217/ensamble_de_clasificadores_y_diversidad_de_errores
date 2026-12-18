#!/usr/bin/env bash
# Compila con JDK 17 y ejecuta TestRunner. Propaga el codigo de salida de Java.
set -euo pipefail
cd "$(dirname "$0")"
mkdir -p build
javac --release 17 -encoding UTF-8 -d build src/*.java src/core/*.java src/data/*.java tests/*.java
exec java -Xmx512m -cp build TestRunner "$@"
