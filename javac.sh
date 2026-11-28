#!/bin/sh
# javac replacement for JRE-only machines: uses the jdk.compiler module bundled in the runtime.
exec java -m jdk.compiler/com.sun.tools.javac.Main "$@"
