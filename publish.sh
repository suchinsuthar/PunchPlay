#!/bin/bash
# Puts PunchPlay on GitHub, public, under the account suchinsuthar: bash publish.sh
# Uses the login that GitHub's own tool gh already has on this Mac. The first time it makes the project. After that it
# uploads the changes. It then makes a release for the version in app/version.txt, which is where the stereo finds updates.
set -e
cd "$(dirname "$0")"
ACCOUNT=suchinsuthar; NAME=PunchPlay
VERSION=$(sed -n 's/^version=//p' app/version.txt); NUMBER=$(sed -n 's/^number=//p' app/version.txt)
APK="out/PunchPlay-$VERSION.apk"; PHONE="out/PunchPlay-Phone.apk"
stop() { echo; echo "Stopped: $1"; exit 1; }
command -v gh >/dev/null || stop "gh isn't installed"
[ -f "$APK" ] || stop "$APK is missing. Make it with ./build.sh public"
[ -f "$PHONE" ] && [ "$(cat out/phone-version.txt 2>/dev/null)" = "$VERSION" ] || stop "$PHONE is missing or older. Make it with ./build.sh phone"
unzip -l "$APK" | grep -q assets/car.png && stop "$APK has your car picture inside. Make it again with ./build.sh public"
# Nothing goes public without a yes.
echo "This makes PunchPlay $VERSION public on GitHub. Your stereo and phone will then offer it as an update."
read -r -p "Type yes to go on: " OK || true
[ "$OK" = yes ] || stop "nothing was uploaded"
# Another account may be the active one: this uses the right one and changes nothing.
GH_TOKEN=$(gh auth token --hostname github.com --user "$ACCOUNT" 2>/dev/null) || stop "gh isn't logged in as $ACCOUNT. Run: gh auth login"
export GH_TOKEN
[ "$(gh api user --jq .login)" = "$ACCOUNT" ] || stop "this login belongs to someone else"

# What is new in this version, from CHANGES.md
awk -v v="## $VERSION" '$0==v{on=1;next} /^## /{on=0} on' CHANGES.md > out/notes.md

# The lists that the stereo and the phone read
line() { printf '%s\t%s\t%s\t%s\t26\thttps://github.com/%s/%s/releases/download/v%s/%s\t%s\t%s\n' "$1" "$2" "$NUMBER" "$VERSION" "$ACCOUNT" "$NAME" "$VERSION" "$(basename "$3")" "$(wc -c < "$3" | tr -d ' ')" "$(shasum -a 256 "$3" | cut -d' ' -f1)"; }
{ echo "PUNCHPLAY-APPS 1"; line app.punchplay.stereo PunchPlay "$APK"; } > out/apps.txt
{ echo "PUNCHPLAY-APPS 1"; line app.punchplay.phone "PunchPlay on the phone" "$PHONE"; } > out/phone.txt

[ -d .git ] || git init -q -b main
git config user.name "$ACCOUNT"
git config user.email "$(gh api user --jq .id)+$ACCOUNT@users.noreply.github.com" # Keeps your real address out of the history.
git add -A
BAD=$(git ls-files | grep -E '^private/|\.p12$|\.jks$|key-password|punch\.png|car\.png' || true)
[ -z "$BAD" ] || stop "this must not be uploaded: $BAD"
git remote get-url origin >/dev/null 2>&1 || git remote add origin "https://github.com/$ACCOUNT/$NAME.git"
online() { git -c credential.helper= -c credential.helper='!gh auth git-credential' "$@"; }
if gh repo view "$ACCOUNT/$NAME" >/dev/null 2>&1; then
  # The code may already be on GitHub, sent from elsewhere: go on from there and never over something newer.
  online fetch -q origin main
  THERE=$(git show FETCH_HEAD:app/version.txt | sed -n 's/^number=//p')
  [ "${THERE:-0}" -le "$NUMBER" ] || stop "GitHub already has a newer version than this folder"
  if ! git rev-parse -q --verify HEAD >/dev/null || git merge-base --is-ancestor HEAD FETCH_HEAD; then git reset -q --soft FETCH_HEAD
  elif ! git merge-base --is-ancestor FETCH_HEAD HEAD; then stop "GitHub has changes that this folder doesn't have"; fi
else
  gh repo create "$ACCOUNT/$NAME" --public --description "Home screen for the Android stereo in a petrol Tata Punch: petrol, trips, music, maps and live OBD data"
fi
git diff --cached --quiet || git commit -q -m "PunchPlay $VERSION"
online push -q -u origin main
if gh release view "v$VERSION" -R "$ACCOUNT/$NAME" >/dev/null 2>&1; then
  echo "Version $VERSION is already released. For a new one, raise both numbers in app/version.txt and build again."
else
  gh release create "v$VERSION" "$APK" "$PHONE" out/apps.txt out/phone.txt -R "$ACCOUNT/$NAME" --target main --title "PunchPlay $VERSION" --notes-file out/notes.md
fi
echo; echo "Done: https://github.com/$ACCOUNT/$NAME"
