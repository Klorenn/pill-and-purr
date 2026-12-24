#!/bin/bash
# Crea (la primera vez) tu llave de subida y arma el paquete para Google Play.
set -euo pipefail
cd "$(dirname "$0")/.."
export JAVA_HOME="${JAVA_HOME:-/Applications/Android Studio.app/Contents/jbr/Contents/Home}"
export PILL_KEYSTORE="${PILL_KEYSTORE:-$HOME/Documents/Llave Pill and Purr/subida.jks}"
KT="$JAVA_HOME/bin/keytool"
if [ -z "${PILL_PASSWORD:-}" ]; then
  if [ -f "$PILL_KEYSTORE" ]; then read -rsp "Contraseña de tu llave: " PILL_PASSWORD; echo
  else
    echo "Vamos a crear tu llave. Guarda la contraseña en tu gestor de contraseñas."
    read -rsp "Contraseña nueva (8 o más caracteres): " PILL_PASSWORD; echo
    read -rsp "Repítela: " again; echo
    [ "$PILL_PASSWORD" = "$again" ] || { echo "No coinciden. Vuelve a intentarlo."; exit 1; }
    [ ${#PILL_PASSWORD} -ge 8 ] || { echo "Es muy corta. Vuelve a intentarlo."; exit 1; }
  fi
fi
export PILL_PASSWORD
if [ ! -f "$PILL_KEYSTORE" ]; then
  mkdir -p "$(dirname "$PILL_KEYSTORE")"
  "$KT" -genkeypair -keystore "$PILL_KEYSTORE" -storetype PKCS12 -alias pill-and-purr -keyalg RSA -keysize 4096 -validity 10000 \
    -dname "CN=Pill and Purr" -storepass:env PILL_PASSWORD -keypass:env PILL_PASSWORD
  chmod 600 "$PILL_KEYSTORE"
  echo "Llave creada en: $PILL_KEYSTORE. Haz una copia fuera de esta Mac."
fi
"$KT" -list -keystore "$PILL_KEYSTORE" -storepass:env PILL_PASSWORD >/dev/null || { echo "La contraseña no abre la llave."; exit 1; }
# habitos: sin nada médico, mientras la cuenta de Google sea personal. play: completa, para la cuenta de empresa.
ED="${PILL_EDICION:-habitos}"
./gradlew --no-daemon "bundle$(tr "[:lower:]" "[:upper:]" <<<"${ED:0:1}")${ED:1}Release" -q
mkdir -p play; OUT="${PILL_OUT:-play/Pill-and-Purr.aab}"
cp "app/build/outputs/bundle/${ED}Release/app-$ED-release.aab" "$OUT"
echo "Listo: $OUT (edición $ED)"
