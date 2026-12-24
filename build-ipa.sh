#!/bin/bash
# Builds an unsigned SubKeeper.ipa next to this script. Needs a Mac with Xcode 16 or newer
# (Xcode 26 for the Liquid Glass look on iOS 26).
#
#   ./build-ipa.sh
#
# Sign the result with your own certificate before installing it.
set -euo pipefail
cd "$(dirname "$0")"

xcodebuild -project SubKeeper.xcodeproj -scheme SubKeeper \
  -configuration Release -sdk iphoneos -destination 'generic/platform=iOS' \
  -derivedDataPath build \
  CODE_SIGNING_ALLOWED=NO CODE_SIGNING_REQUIRED=NO CODE_SIGN_IDENTITY="" \
  build

STAGE=$(mktemp -d)
mkdir "$STAGE/Payload"
cp -R build/Build/Products/Release-iphoneos/SubKeeper.app "$STAGE/Payload/"
rm -f SubKeeper.ipa
(cd "$STAGE" && zip -qry SubKeeper.ipa Payload)
mv "$STAGE/SubKeeper.ipa" .
rm -rf "$STAGE"
ls -lh SubKeeper.ipa
