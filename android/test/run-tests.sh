#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")/../.." && pwd)"
ANDROID_DIR="$ROOT_DIR/android"
TEST_BUILD="$ANDROID_DIR/build/test-classes"
SDK_ROOT="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Library/Android/sdk}}"
JAR="$SDK_ROOT/platforms/android-33/android.jar"

rm -rf "$TEST_BUILD"
mkdir -p "$TEST_BUILD"

# Compile pure-Java test shims (org.json + RectF) + pure-Java production classes + SmokeTest
javac --release 11 -Xlint:-options,-deprecation \
    -classpath "$JAR" \
    -d "$TEST_BUILD" \
    "$ANDROID_DIR/test/org/json/JSONException.java" \
    "$ANDROID_DIR/test/org/json/JSONObject.java" \
    "$ANDROID_DIR/test/org/json/JSONArray.java" \
    "$ANDROID_DIR/test/android/graphics/RectF.java" \
    "$ANDROID_DIR/src/com/daylight/solos/contextual/ipc/ContextualSlotContract.java" \
    "$ANDROID_DIR/src/com/daylight/solos/contextual/artifact/"*.java \
    "$ANDROID_DIR/src/com/daylight/solos/contextual/model/"*.java \
    "$ANDROID_DIR/src/com/daylight/solos/contextual/core/ShimEventBus.java" \
    "$ANDROID_DIR/src/com/daylight/solos/contextual/core/ForegroundAppObserverService.java" \
    "$ANDROID_DIR/src/com/daylight/solos/contextual/core/ForegroundAppPoller.java" \
    "$ANDROID_DIR/src/com/daylight/solos/contextual/shade/SolTheme.java" \
    "$ANDROID_DIR/src/com/daylight/solos/contextual/store/ArchetypeClassifier.java" \
    "$ANDROID_DIR/src/com/daylight/solos/contextual/store/ShimRegistryStore.java" \
    "$ANDROID_DIR/src/com/daylight/solos/contextual/ai/"*.java \
    "$ANDROID_DIR/src/com/daylight/solos/contextual/io/VoiceCommandRouter.java" \
    "$ANDROID_DIR/src/com/daylight/solos/contextual/io/InputModalityEngine.java" \
    "$ANDROID_DIR/src/com/daylight/solos/contextual/io/SemanticScreenReader.java" \
    "$ANDROID_DIR/src/com/daylight/solos/contextual/io/ViewTransformEngine.java" \
    "$ANDROID_DIR/src/com/daylight/solos/contextual/io/MicroAppletRuntime.java" \
    "$ANDROID_DIR/src/com/daylight/solos/contextual/io/MemoryVaultStore.java" \
    "$ANDROID_DIR/src/com/daylight/solos/contextual/io/CrossAppPipeEngine.java" \
    "$ANDROID_DIR/src/com/daylight/solos/contextual/engine/LightRingGeometry.java" \
    "$ANDROID_DIR/src/com/daylight/solos/contextual/engine/DisplayFrontlightController.java" \
    "$ANDROID_DIR/src/com/daylight/solos/contextual/ink/InkStroke.java" \
    "$ANDROID_DIR/src/com/daylight/solos/contextual/ink/StrokeClassifier.java" \
    "$ANDROID_DIR/src/com/daylight/solos/contextual/ink/SpatialDiagramMatcher.java" \
    "$ANDROID_DIR/src/com/daylight/solos/contextual/ink/OcrPipeline.java" \
    "$ANDROID_DIR/src/com/daylight/solos/contextual/ink/TodoistApiClient.java" \
    "$ANDROID_DIR/src/com/daylight/solos/contextual/ink/StylusChecklistOverlay.java" \
    "$ANDROID_DIR/test/SmokeTest.java"

# Put TEST_BUILD BEFORE android.jar so real org.json & RectF run instead of android.jar stubs
java -cp "$TEST_BUILD:$JAR" SmokeTest "$ROOT_DIR"
