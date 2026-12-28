#!/bin/bash
# Attaches a package to the GitHub Release of the version in project.yml, creating that if need be, and makes sure that
# it is really there. Connections break, and a release can vanish while it is being made, so nothing is taken for granted.
# usage: .github/publish.sh SubKeeper.apk        (needs GH_TOKEN, GITHUB_REPOSITORY and GITHUB_SHA)
set -u
FILE=$(realpath "$1")
cd "$(dirname "$0")/.."
VERSION=$(sed -nE 's/^ *MARKETING_VERSION: *"([^"]+)".*/\1/p' project.yml | head -1)
BUILD=$(sed -nE 's/^ *CURRENT_PROJECT_VERSION: *"([^"]+)".*/\1/p' project.yml | head -1)
TAG="v$VERSION"
NAME=$(basename "$FILE")
SIZE=$(stat -c %s "$FILE")
NOTES="SubKeeper $VERSION (build $BUILD). Changes: see the commit history."
# Notes written by hand, as long as they are about this version.
if head -1 .github/release-notes.md 2>/dev/null | grep -qF "$VERSION"; then NOTES=$(cat .github/release-notes.md); fi

for try in 1 2 3 4 5; do
  # Without a file it is public at once. With one it would be a draft until the upload is through.
  gh release view "$TAG" >/dev/null 2>&1 || gh release create "$TAG" --target "$GITHUB_SHA" --title "SubKeeper $VERSION" --notes "$NOTES"
  gh release upload "$TAG" "$FILE" --clobber && gh release edit "$TAG" --draft=false --title "SubKeeper $VERSION" --notes "$NOTES"
  # Drafts are not found under their tag, so this only counts what everyone can download.
  THERE=$(gh api "repos/$GITHUB_REPOSITORY/releases/tags/$TAG" -q ".assets[] | select(.name == \"$NAME\" and .state == \"uploaded\") | .size" 2>/dev/null)
  if [ "$THERE" = "$SIZE" ]; then echo "Published $NAME ($SIZE bytes) in $TAG"; exit 0; fi
  echo "$NAME is not in $TAG yet (attempt $try)"
  sleep $((try * ${PAUSE:-10}))
done
echo "::error::$NAME could not be published in $TAG"
exit 1
