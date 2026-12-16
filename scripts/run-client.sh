#!/bin/sh
cd "$(dirname "$0")/.." || exit 1
mvn -q compile dependency:build-classpath -Dmdep.outputFile=target/cp.txt || exit 1
exec java -cp "target/classes:$(cat target/cp.txt)" airport.client.ClientMain "$@"
