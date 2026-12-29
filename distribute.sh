#!/bin/sh
# Builds the release APK and uploads it to Firebase App Distribution (Firebase project "Dialer").
# Upload only: the app has no Firebase SDK and no INTERNET permission.
#
#   ./distribute.sh "What changed"
#   ./distribute.sh --no-recorder "What changed"   (without call recording, for other phones)
#
# Testers: $DIALER_TESTERS (comma-separated emails), or else only the account the Firebase CLI is
# logged in with. Bump versionCode in app/build.gradle.kts first, so phones see it as an update.
set -e
cd "$(dirname "$0")"

APP_ID="1:345422246045:android:6d52962243d5c3d111e474"
PROJECT="dialer-a52dc6"
VARIANT=release
TASK=assembleRelease
if [ "$1" = "--no-recorder" ]; then VARIANT=noRecorder; TASK=assembleNoRecorder; shift; fi
NOTES="${1:?Usage: ./distribute.sh \"release notes\"}"

if [ -z "$DIALER_TESTERS" ]; then
  DIALER_TESTERS=$(firebase login:list --json | python -c "import sys, json; r = json.load(sys.stdin).get('result', []); print(r[0]['user']['email'] if r else '')")
fi
[ -n "$DIALER_TESTERS" ] || { echo "Not logged in: run firebase login"; exit 1; }

export JAVA_HOME="${JAVA_HOME:-/c/Program Files/Android/Android Studio/jbr}"
./gradlew --console=plain "$TASK"

firebase appdistribution:distribute "app/build/outputs/apk/$VARIANT/app-$VARIANT.apk" \
  --app "$APP_ID" --project "$PROJECT" --release-notes "$NOTES" --testers "$DIALER_TESTERS"
