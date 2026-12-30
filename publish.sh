#!/bin/bash
# Puts PunchPlay on GitHub, public, under the account suchinsuthar: bash publish.sh
# Uses the login that GitHub's own tool gh already has on this Mac. The first time it makes the project. After that it
# uploads the changes. It then makes a release for the version in app/version.txt, which is where the stereo finds updates.
set -e
cd "$(dirname "$0")"
ACCOUNT=suchinsuthar; NAME=PunchPlay
VERSION=$(sed -n 's/^version=//p' app/version.txt); NUMBER=$(sed -n 's/^number=//p' app/version.txt)
APK="out/PunchPlay-$VERSION.apk"
stop() { echo; echo "Stopped: $1"; exit 1; }
command -v gh >/dev/null || stop "gh isn't installed"
[ -f "$APK" ] || stop "$APK is missing. Make it with ./build.sh public"
unzip -l "$APK" | grep -q assets/car.png && stop "$APK has your car picture inside. Make it again with ./build.sh public"
# Another account may be the active one: this uses the right one and changes nothing.
GH_TOKEN=$(gh auth token --hostname github.com --user "$ACCOUNT" 2>/dev/null) || stop "gh isn't logged in as $ACCOUNT. Run: gh auth login"
export GH_TOKEN
[ "$(gh api user --jq .login)" = "$ACCOUNT" ] || stop "this login belongs to someone else"

# What is new in this version, from CHANGES.md
awk -v v="## $VERSION" '$0==v{on=1;next} /^## /{on=0} on' CHANGES.md > out/notes.md

# The list the stereo reads
SIZE=$(wc -c < "$APK" | tr -d ' '); SUM=$(shasum -a 256 "$APK" | cut -d' ' -f1)
{ echo "PUNCHPLAY-APPS 1"; printf 'app.punchplay.stereo\tPunchPlay\t%s\t%s\t26\thttps://github.com/%s/%s/releases/download/v%s/PunchPlay-%s.apk\t%s\t%s\n' "$NUMBER" "$VERSION" "$ACCOUNT" "$NAME" "$VERSION" "$VERSION" "$SIZE" "$SUM"; } > out/apps.txt

[ -d .git ] || git init -q -b main
git config user.name "$ACCOUNT"
git config user.email "$(gh api user --jq .id)+$ACCOUNT@users.noreply.github.com" # Keeps your real address out of the history.
git add -A
BAD=$(git ls-files | grep -E '^private/|\.p12$|\.jks$|key-password|punch\.png|car\.png' || true)
[ -z "$BAD" ] || stop "this must not be uploaded: $BAD"
git diff --cached --quiet || git commit -q -m "PunchPlay $VERSION"
if ! gh repo view "$ACCOUNT/$NAME" >/dev/null 2>&1; then
  gh repo create "$ACCOUNT/$NAME" --public --description "Home screen for the Android stereo in a petrol Tata Punch: petrol, trips, music, maps and live OBD data"
fi
git remote get-url origin >/dev/null 2>&1 || git remote add origin "https://github.com/$ACCOUNT/$NAME.git"
git -c credential.helper= -c credential.helper='!gh auth git-credential' push -q -u origin main
if gh release view "v$VERSION" -R "$ACCOUNT/$NAME" >/dev/null 2>&1; then
  echo "Version $VERSION is already released. For a new one, raise both numbers in app/version.txt and build again."
else
  gh release create "v$VERSION" "$APK" out/apps.txt -R "$ACCOUNT/$NAME" --target main --title "PunchPlay $VERSION" --notes-file out/notes.md
fi
echo; echo "Done: https://github.com/$ACCOUNT/$NAME"
