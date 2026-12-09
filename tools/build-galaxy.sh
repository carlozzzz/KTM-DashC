#!/usr/bin/env bash
# Build the original package for the Galaxy custom ROM. Never copy key material into the repository.
set -euo pipefail
repo="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)"
: "${ANDROID_PLATFORM_TREE:?Set ANDROID_PLATFORM_TREE to the compatible Android platform checkout}"
: "${DASHOS_PLATFORM_KEY:?Path to the authorized platform PK8 key (outside the repo)}"
: "${DASHOS_PLATFORM_CERT:?Path to its X.509 certificate (outside the repo)}"
p="$ANDROID_PLATFORM_TREE"
export PATH="$p/prebuilts/jdk/jdk17/linux-x86/bin:$PATH"
bt="$p/out/host/linux-x86/bin"
sdk="$p/prebuilts/sdk/33/public/android.jar"
w="$(mktemp -d)"
trap 'rm -rf -- "$w"' EXIT
cd "$w"
cp -R "$repo/app/"{src,res,AndroidManifest.xml} .
cp -R "$repo/tests" .
mkdir gen classes test dex
"$bt/aapt2" compile --dir res -o res.zip
"$bt/aapt2" link -I "$sdk" --manifest AndroidManifest.xml --java gen -o unsigned.apk res.zip
mapfile -d '' -t sources < <(find src gen -name '*.java' -print0 | sort -z)
javac --release 8 -encoding UTF-8 -cp "$sdk" -d classes "${sources[@]}"
javac --release 8 -encoding UTF-8 -cp "classes:$sdk" -d test tests/*Test.java
for file in tests/*Test.java; do
    name="${file##*/}"; name="${name%.java}"
    java -cp "classes:test:$sdk" "it.antoniogiudice.ktm690dash.$name"
    echo "PASS: $name"
done
jar cf classes.jar -C classes .
"$bt/d8" --min-api 33 --lib "$sdk" --output dex classes.jar
cp dex/classes*.dex .
"$p/prebuilts/sdk/tools/linux/bin/aapt" add unsigned.apk classes*.dex
"$bt/zipalign" -f -p 4 unsigned.apk aligned.apk
mkdir -p "$repo/build"
version="$(sed -n 's/.*android:versionName="\([^"]*\)".*/\1/p' AndroidManifest.xml | head -1)"
[[ "$version" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]]
out="$repo/build/KTMDashOS-$version.apk"
"$bt/apksigner" sign --key "$DASHOS_PLATFORM_KEY" --cert "$DASHOS_PLATFORM_CERT" --v4-signing-enabled false --out "$out" aligned.apk
"$bt/zipalign" -c -p 4 "$out"
"$bt/apksigner" verify --verbose --print-certs "$out"
printf 'Galaxy APK: %s\n' "$out"