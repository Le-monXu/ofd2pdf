#!/usr/bin/env bash
# 使用 jpackage 生成自包含的安装包（自带 JRE）。
# 注意：jpackage 必须在与目标架构一致的主机上运行。
#  - 在 x86_64 上构建 x86_64 包
#  - 在 3A6000 (loongarch64) 上构建 loongarch64 包
set -euo pipefail
cd "$(dirname "$0")/.."

ARCH="${1:-$(uname -m)}"
case "$ARCH" in
  amd64|x86_64)  JP_ARCH=amd64 ;;
  arm64|aarch64) JP_ARCH=arm64 ;;
  loongarch64|loong64) JP_ARCH=loongarch64 ;;
  *) echo "✗ 未知架构: $ARCH"; exit 1 ;;
esac

JAR="target/ofd2pdf-1.0.0-all.jar"
[[ -f $JAR ]] || { echo "✗ 请先执行 ./scripts/build.sh"; exit 1; }

mkdir -p dist

jpackage \
  --type deb \
  --name ofd2pdf \
  --app-version 1.0.0 \
  --vendor "ofd2pdf" \
  --description "OFD to PDF converter for Loongson 3A6000 + UOS" \
  --input target \
  --main-jar ofd2pdf-1.0.0-all.jar \
  --main-class io.github.ofd2pdf.App \
  --dest dist \
  --linux-shortcut \
  --linux-menu-group "Office" \
  --linux-deb-maintainer "dev@example.com" \
  --linux-deb-summary "OFD to PDF" \
  --java-options "-Dfile.encoding=UTF-8"

echo
echo "==> 产物："
ls -lh dist/ofd2pdf_*.deb 2>/dev/null || true
