#!/bin/bash
# Builds PunchPlay without Android Studio and without Gradle: ./build.sh [public|private|phone]
# Needs a JDK 17 or newer, and from the Android SDK only platforms/android-36 and build-tools.
# A second word, songs, adds the access to notifications that song names need. In India and some other countries Google
# Play Protect then blocks the app, so it is left out otherwise.
# private (the usual one) puts your own car picture from private/punch.png inside. public leaves it out. phone is the phone app.
set -e
cd "$(dirname "$0")"
KIND="${1:-private}"; SONGS="$2"
for s in "$ANDROID_HOME" "$HOME/Android" "$HOME/Library/Android/sdk" "$HOME/Android/Sdk"; do [ -f "$s/platforms/android-36/android.jar" ] && SDK="$s" && break; done
[ -n "$SDK" ] || { echo "Android's platform 36 isn't on this computer. Get it with: sdkmanager 'platforms;android-36' 'build-tools;35.0.0'"; exit 1; }
JAR="$SDK/platforms/android-36/android.jar"
BT="${BUILD_TOOLS:-$(ls -d "$SDK"/build-tools/* | sort -V | tail -1)}"
AAPT="${AAPT2:-$BT/aapt2}"; ALIGN="${ZIPALIGN:-$BT/zipalign}"
VERSION=$(sed -n 's/^version=//p' app/version.txt); NUMBER=$(sed -n 's/^number=//p' app/version.txt)
KEY="${PUNCHPLAY_KEY:-private/punchplay.p12}"; PASS="${PUNCHPLAY_KEY_PASSWORD:-$(cat private/key-password.txt 2>/dev/null || true)}"
[ -f "$KEY" ] || { echo "The signing key $KEY is missing. Without the same key the stereo refuses updates."; exit 1; }
B=$(mktemp -d); trap 'rm -rf "$B"' EXIT
mkdir -p "$B/classes" "$B/gen" "$B/assets" "$B/dex" "$B/res" out
cp assets/* NOTICE "$B/assets/"
cp -R res/. "$B/res/"
MANIFEST=app/AndroidManifest.xml; TARGET=28; OTHER=phone; OUT="out/PunchPlay-$VERSION.apk"
case "$KIND" in
  private) OUT="out/PunchPlay-$VERSION-my-car.apk"; [ -f private/punch.png ] && cp private/punch.png "$B/assets/car.png";;
  phone) MANIFEST=phone/AndroidManifest.xml; TARGET=35; OTHER=stereo; OUT="out/PunchPlay-Phone.apk"; cp -R phone/res/. "$B/res/";;
  public) ;;
  *) echo "Say public, private or phone"; exit 1;;
esac
cp "$MANIFEST" "$B/AndroidManifest.xml"
if [ "$SONGS" = songs ]; then OUT="${OUT%.apk}-with-song-names.apk"; else sed '/"\.MediaAccess"/,/<\/service>/d' "$MANIFEST" > "$B/AndroidManifest.xml"; fi
"$AAPT" compile --dir "$B/res" -o "$B/res.zip"
"$AAPT" link -I "$JAR" --manifest "$B/AndroidManifest.xml" --min-sdk-version 26 --target-sdk-version "$TARGET" --version-code "$NUMBER" --version-name "$VERSION" -A "$B/assets" --java "$B/gen" -o "$B/base.apk" "$B/res.zip"
find app/src/main/java "$B/gen" -name '*.java' -not -path "*/$OTHER/*" > "$B/sources"
javac -nowarn -Xlint:-options --release 11 -cp "$JAR" -d "$B/classes" @"$B/sources"
(cd "$B/classes" && jar cf ../classes.jar .)
java -cp "$BT/lib/d8.jar" com.android.tools.r8.D8 --release --min-api 26 --lib "$JAR" --output "$B/dex" "$B/classes.jar"
(cd "$B/dex" && zip -q -X ../base.apk classes*.dex)
rm -f "$OUT"
"$ALIGN" -f -p 4 "$B/base.apk" "$B/aligned.apk"
java -jar "$BT/lib/apksigner.jar" sign --ks "$KEY" --ks-type PKCS12 --ks-pass "pass:$PASS" --out "$OUT" "$B/aligned.apk"
rm -f "$OUT.idsig"
java -jar "$BT/lib/apksigner.jar" verify --min-sdk-version 26 "$OUT"
[ "$KIND" = phone ] && echo "$VERSION" > out/phone-version.txt
ls -l "$OUT"
