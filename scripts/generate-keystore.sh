#!/usr/bin/env bash
# Membuat keystore rilis + keystore.properties lokal + (opsional) mencetak nilai GitHub Secrets.
# Pemakaian: bash scripts/generate-keystore.sh [alias]
# SIMPAN BACKUP editor-release.jks & sandi! Jika hilang, pembaruan app tidak bisa dipasang di atas versi lama.
set -euo pipefail
cd "$(dirname "$0")/.."
ALIAS="${1:-editor}"
JKS="editor-release.jks"
[ -e "$JKS" ] && { echo "$JKS sudah ada, tidak ditimpa."; exit 1; }
read -rsp "Sandi keystore (min 6 karakter): " PASS; echo
keytool -genkeypair -v -keystore "$JKS" -alias "$ALIAS" -keyalg RSA -keysize 2048 -validity 10000 \
  -storepass "$PASS" -keypass "$PASS" -dname "CN=Editor, O=Editor, C=ID"
cat > keystore.properties <<PROPS
storeFile=$JKS
storePassword=$PASS
keyAlias=$ALIAS
keyPassword=$PASS
PROPS
echo
echo "Selesai. keystore.properties dibuat (sudah di-gitignore)."
echo "Untuk GitHub Actions, tambahkan Secrets berikut (Settings > Secrets and variables > Actions):"
echo "  KEYSTORE_BASE64   = hasil dari: base64 -w0 $JKS   (macOS: base64 -i $JKS)"
echo "  KEYSTORE_PASSWORD = (sandi tadi)"
echo "  KEY_ALIAS         = $ALIAS"
echo "  KEY_PASSWORD      = (sandi tadi)"
