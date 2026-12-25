#!/usr/bin/env bash
# Compile et signe l'appli Android du poêle (écran complet et widgets), sans Android Studio ni Gradle.
#
# Outils (Ubuntu / Debian) : sudo apt-get install aapt aidl dalvik-exchange zipalign apksigner openjdk-17-jdk-headless
# Les classes et ressources d'Android 14 (API 34) viennent de Maven Central (org.robolectric:android-all), gardées en
# cache ; l'aapt de Debian ne sait pas lire les ressources compactes d'Android 15. Cible : Android 15 (targetSdk 35).
#
# Signature : la même clé doit servir pour toutes les versions (sinon Android refuse la mise à jour).
# Elle n'est JAMAIS dans git : chemin dans POELE_CLE (défaut /mnt/project-files/android/cle-poele.jks),
# mot de passe dans le fichier POELE_CLE.mdp à côté. Sans clé, le script en crée une.
#
# Résultat : poele.apk à la racine du dépôt (servie par GitHub Pages à côté de la page).
set -euo pipefail

ICI="$(cd "$(dirname "$0")" && pwd)"
RACINE="$(dirname "$ICI")"
CACHE="${XDG_CACHE_HOME:-$HOME/.cache}/poele-android"
ANDROID_ALL_VERSION="14-robolectric-10818077"
FRAMEWORK="$CACHE/framework-$ANDROID_ALL_VERSION.apk"   # ressources d'Android, non compressées pour aapt
ANDROID_JAR="$CACHE/android-all-$ANDROID_ALL_VERSION.jar"
CLE="${POELE_CLE:-/mnt/project-files/android/cle-poele.jks}"
SORTIE="$RACINE/poele.apk"
B="$ICI/build"

read -r VERSION_CODE VERSION_NAME < "$ICI/version.txt"

mkdir -p "$CACHE"
if [ ! -s "$ANDROID_JAR" ]; then
  echo "Téléchargement des classes d'Android 14…"
  curl -fsSL -o "$ANDROID_JAR.tmp" \
    "https://repo1.maven.org/maven2/org/robolectric/android-all/$ANDROID_ALL_VERSION/android-all-$ANDROID_ALL_VERSION.jar"
  mv "$ANDROID_JAR.tmp" "$ANDROID_JAR"
fi
if [ ! -s "$FRAMEWORK" ]; then
  T="$(mktemp -d)"
  (cd "$T" && unzip -q "$ANDROID_JAR" AndroidManifest.xml resources.arsc && zip -q -0 "$FRAMEWORK" AndroidManifest.xml resources.arsc)
  rm -rf "$T"
fi

rm -rf "$B" && mkdir -p "$B/gen/fr/poele" "$B/classes"

cat > "$B/gen/fr/poele/BuildInfo.java" <<EOF
package fr.poele;
/** Généré par build.sh. */
final class BuildInfo { static final String VERSION = "$VERSION_NAME"; private BuildInfo() {} }
EOF

echo "Ressources…"
aapt package -f -m -J "$B/gen" -M "$ICI/AndroidManifest.xml" -S "$ICI/res" -I "$FRAMEWORK" \
  --min-sdk-version 24 --target-sdk-version 35 \
  --version-code "$VERSION_CODE" --version-name "$VERSION_NAME" \
  -F "$B/res.apk"

echo "Interfaces de Chrome…"
find "$ICI/aidl" -name '*.aidl' | while read -r f; do aidl -p"$ICI/aidl/android.preprocessed" -I"$ICI/aidl" -o"$B/gen" "$f"; done

echo "Java…"
find "$ICI/src" "$B/gen" -name '*.java' > "$B/sources.txt"
javac -encoding UTF-8 --release 8 -nowarn -Xlint:-options -cp "$ANDROID_JAR" -d "$B/classes" @"$B/sources.txt"

echo "Dex…"
dalvik-exchange --dex --min-sdk-version=24 --output="$B/classes.dex" "$B/classes"

echo "Assemblage…"
cp "$B/res.apk" "$B/brut.apk"
(cd "$B" && aapt add -f brut.apk classes.dex > /dev/null)
zipalign -f -p 4 "$B/brut.apk" "$B/aligne.apk"

if [ ! -f "$CLE" ]; then
  echo "Aucune clé de signature : création de $CLE (à garder précieusement, hors de git)."
  mkdir -p "$(dirname "$CLE")"
  head -c 24 /dev/urandom | base64 | tr -d '/+=' > "$CLE.mdp"
  chmod 600 "$CLE.mdp"
  keytool -genkeypair -keystore "$CLE" -storetype PKCS12 -alias poele -keyalg RSA -keysize 3072 \
    -validity 36500 -dname "CN=Poele" -storepass:file "$CLE.mdp" -keypass:file "$CLE.mdp" > /dev/null
fi

apksigner sign --ks "$CLE" --ks-pass "file:$CLE.mdp" --ks-key-alias poele \
  --min-sdk-version 24 --v4-signing-enabled false --out "$SORTIE" "$B/aligne.apk"
apksigner verify --min-sdk-version 24 "$SORTIE"
echo "OK : $SORTIE (version $VERSION_NAME, $(du -k "$SORTIE" | cut -f1) Ko)"
