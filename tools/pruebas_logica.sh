#!/bin/bash
set -o pipefail
# Compila y corre las pruebas de lógica pura (paquete awareness) sin Minecraft.
cd /home/claude/saqueadores
CP=/opt/gradle-8.14.3/lib/junit-4.13.2.jar:/opt/gradle-8.14.3/lib/hamcrest-core-1.3.jar
rm -rf /tmp/sq/out && mkdir -p /tmp/sq/out
javac -nowarn -d /tmp/sq/out -cp $CP $(ls src/main/java/com/saqueadores/awareness/*.java src/main/java/com/saqueadores/voice/Situation.java src/main/java/com/saqueadores/voice/VoiceRules.java src/main/java/com/saqueadores/patrol/PatrolMath.java src/main/java/com/saqueadores/patrol/PatrolRegistry.java src/main/java/com/saqueadores/tacz/WeightedPick.java src/main/java/com/saqueadores/player/PlayerSound.java src/main/java/com/saqueadores/player/InjuryTracker.java src/main/java/com/saqueadores/player/BreathingLoop.java src/main/java/com/saqueadores/player/DuckFader.java 2>/dev/null | grep -vE "Perception|NoiseEvents") src/test/java/com/saqueadores/awareness/*.java src/test/java/com/saqueadores/voice/*.java src/test/java/com/saqueadores/patrol/*.java src/test/java/com/saqueadores/tacz/*.java src/test/java/com/saqueadores/player/*.java 2>&1 | grep -v "Picked up" 
java -cp /tmp/sq/out:$CP org.junit.runner.JUnitCore $(cd src/test/java && ls com/saqueadores/awareness/*Test.java com/saqueadores/voice/*Test.java com/saqueadores/patrol/*Test.java com/saqueadores/tacz/*Test.java com/saqueadores/player/*Test.java | sed 's/\.java$//; s#/#.#g') 2>&1 | grep -v "Picked up"
