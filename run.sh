#!/bin/sh
DIR="$(cd "$(dirname "$0")" && pwd)"
JAVA_HOME=/opt/homebrew/Cellar/openjdk/25.0.2/libexec/openjdk.jdk/Contents/Home
if [ ! -d "$JAVA_HOME" ]; then
    # Fallback: try system java
    JAVA_HOME="$(/usr/libexec/java_home 2>/dev/null || echo /usr)"
fi
exec "$JAVA_HOME/bin/java" --enable-native-access=ALL-UNNAMED -jar "$DIR/target/hello-bergur-1.0-SNAPSHOT.jar"
