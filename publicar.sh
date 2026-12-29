#!/usr/bin/env bash
# Bosque · publica una versión nueva en GitHub.
#   ./publicar.sh            → revisa, arma el APK firmado, pregunta y publica
#   ./publicar.sh --ensayo   → todo menos publicar
# Antes: subir versionCode y versionName en app/build.gradle.kts, guardar y hacer git push.
set -Eeuo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")"
APP=bosque; NOMBRE="Bosque"; REPO=presionlab-code/bosque
ENSAYO=""; [[ "${1:-}" == --ensayo ]] && ENSAYO=1
error() { printf '\n  ✗ %s\n\n' "$1" >&2; exit 1; }
V=$(sed -n 's/.*versionName *= *"\([^"]*\)".*/\1/p' app/build.gradle.kts | head -1); [[ -n "$V" ]] || error "No encuentro versionName en app/build.gradle.kts"
if [[ -z "$ENSAYO" ]]; then
  [[ -z "$(git status --porcelain)" ]] || error "Hay cambios sin guardar (git status)"
  git fetch -q origin
  [[ "$(git branch --show-current)" == main && "$(git rev-parse HEAD)" == "$(git rev-parse origin/main)" ]] || error "main tiene que estar igual que en GitHub"
  ! gh release view "v$V" -R "$REPO" >/dev/null 2>&1 || error "La versión $V ya está publicada: sube versionCode y versionName"
fi
GRADLE=(./gradlew); command -v mise >/dev/null && GRADLE=(mise exec java@temurin-21 -- ./gradlew)
rm -f app/build/outputs/apk/release/*.apk
"${GRADLE[@]}" -q :app:assembleRelease
APK=app/build/outputs/apk/release/app-release.apk
[[ -s "$APK" ]] || error "El APK salió sin firmar: falta la llave de PresionLAB en ~/Llaves"
cp "$APK" "app/build/$APP-$V.apk"; ls -lh "app/build/$APP-$V.apk"
if [[ -n "$ENSAYO" ]]; then echo "Ensayo completo: no se publicó nada."; exit 0; fi
read -r -p "¿Publicar $NOMBRE $V? [s/N]: " r; [[ "$r" =~ ^[sS] ]] || exit 0
read -r -p "Novedades (una línea): " notas
gh release create "v$V" "app/build/$APP-$V.apk" -R "$REPO" --target "$(git rev-parse HEAD)" --title "$NOMBRE $V" --notes "${notas:-$NOMBRE $V}"
git fetch -q --tags
echo "✓ Publicado. El botón Actualizar ya baja la $V."
