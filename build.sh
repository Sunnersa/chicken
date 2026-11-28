#!/bin/sh
# Compiles the core + tests and runs the self-test suite. Needs only Java 17+ (a full JDK, or a JRE that
# bundles the jdk.compiler module, in which case ./javac.sh is used automatically).
set -e
cd "$(dirname "$0")"
rm -rf out && mkdir out
if command -v javac >/dev/null 2>&1; then JAVAC=javac; else JAVAC=./javac.sh; fi
$JAVAC -Xlint:all -d out $(find src -name '*.java')
java -cp out io.github.adaptiveparticles.core.CoreSelfTest
