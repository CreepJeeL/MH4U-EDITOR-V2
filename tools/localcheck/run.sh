#!/usr/bin/env bash
# Verifikasi tingkat-JVM TANPA Android SDK. Hanya butuh JDK 11+ (javac). Opsional: MH4U_USER1=/path/ke/user1
#   bash tools/localcheck/run.sh
#   MH4U_USER1=$HOME/user1 bash tools/localcheck/run.sh      # ikut menguji save asli Anda (hanya dibaca)
set -euo pipefail
cd "$(dirname "$0")/../.."
OUT="$(mktemp -d)"
trap 'rm -rf "$OUT"' EXIT
if command -v javac >/dev/null 2>&1; then JAVAC=(javac); else JAVAC=(java -m jdk.compiler/com.sun.tools.javac.Main); fi

echo "1) Cek tipe seluruh kode Java (core + UI + tes) terhadap stub Android..."
"${JAVAC[@]}" -nowarn -Xlint:-options -d "$OUT" \
  $(find tools/localcheck/android-stubs tools/localcheck/junit-stubs tools/localcheck/shim app/src/main/java app/src/test/java -name '*.java')
echo "   OK (kompilasi bersih)"

echo "2) Menjalankan tes inti..."
( cd app && java -cp "$OUT" com.example.mh4ueditor.core.CoreSelfTest )
