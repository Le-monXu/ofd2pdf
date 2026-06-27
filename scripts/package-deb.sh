#!/usr/bin/env bash
# 将构建产物打包成 UOS / Debian 系 .deb 安装包。
#
# 用法（在项目根目录）：
#   ./scripts/package-deb.sh loongarch64  # 龙芯 3A6000 / UOS（推荐默认）
#   ./scripts/package-deb.sh amd64        # x86_64
#   ./scripts/package-deb.sh arm64         # ARM64
#
# 注意：dpkg-deb 只负责打包，Architecture 字段为元数据，
# 真正的跨平台能力来自 JVM fat-jar（无需交叉编译）。
# 若使用 jpackage（方式 C），必须在目标架构一致的主机上运行。
set -euo pipefail
cd "$(dirname "$0")/.."

ARCH="${1:-loongarch64}"  # 默认生成龙芯架构包
case "$ARCH" in
  amd64|x86_64) ARCH=amd64 ;;
  arm64|aarch64) ARCH=arm64 ;;
  loongarch64|loong64) ARCH=loongarch64 ;;
  *) echo "✗ 未知架构: $ARCH"; exit 1 ;;
esac

VER="1.0.0"
NAME="ofd2pdf"
DIST="dist/${NAME}_${VER}_${ARCH}"
rm -rf "$DIST"
mkdir -p "$DIST/DEBIAN" "$DIST/opt/${NAME}/bin" "$DIST/opt/${NAME}/lib" \
         "$DIST/usr/bin" \
         "$DIST/usr/share/applications" \
         "$DIST/usr/share/mime/packages" \
         "$DIST/usr/share/icons/hicolor" \
         "$DIST/usr/share/doc/${NAME}"

cp "target/ofd2pdf-1.0.0-all.jar" "$DIST/opt/${NAME}/lib/"
cp scripts/ofd2pdf.sh "$DIST/opt/${NAME}/bin/ofd2pdf"
cp scripts/ofd2pdf-gui.sh "$DIST/opt/${NAME}/bin/ofd2pdf-gui"
cp scripts/ofd2pdf-env-check.sh "$DIST/opt/${NAME}/bin/"
chmod +x "$DIST/opt/${NAME}/bin/"*

# /usr/bin 软链，方便命令行直接调用
ln -sf "/opt/${NAME}/bin/ofd2pdf"     "$DIST/usr/bin/ofd2pdf"
ln -sf "/opt/${NAME}/bin/ofd2pdf-gui" "$DIST/usr/bin/ofd2pdf-gui"

cp deb/ofd2pdf.desktop "$DIST/usr/share/applications/"

# MIME 类型数据库（识别 .ofd 文件扩展名）
cp deb/ofd.xml "$DIST/usr/share/mime/packages/"

# 应用图标（hicolor 标准主题，支持所有桌面环境）
if [[ -d deb/icons ]]; then
    cp -r deb/icons/* "$DIST/usr/share/icons/hicolor/"
fi
cp deb/copyright "$DIST/usr/share/doc/${NAME}/"
cp README.md "$DIST/usr/share/doc/${NAME}/README.md"
gzip -9 -c deb/changelog > "$DIST/usr/share/doc/${NAME}/changelog.gz" 2>/dev/null || true

# 控制文件
cat > "$DIST/DEBIAN/control" <<EOF
Package: ${NAME}
Version: ${VER}
Section: office
Priority: optional
Architecture: ${ARCH}
Depends: default-jre-headless | java11-runtime | java17-runtime | java21-runtime
Recommends: fonts-noto-cjk | fonts-wqy-zenhei
Maintainer: ofd2pdf contributors <dev@example.com>
Description: OFD to PDF converter (CLI + GUI), works on Loongson 3A6000 + UOS
 基于 ofdrw（Apache-2.0）实现的 OFD → PDF 转换工具，
 同时提供命令行与图形界面两种使用方式。
 纯 Java 实现，构建一次即可在 amd64 / arm64 / loongarch64 等
 任意支持 Java 11+ 的 Linux 系统上直接运行。
EOF

cat > "$DIST/DEBIAN/postinst" <<'EOF'
#!/bin/sh
set -e
# 注册桌面入口
if command -v update-desktop-database >/dev/null 2>&1; then
    update-desktop-database -q /usr/share/applications 2>/dev/null || true
fi
# 注册 MIME 类型（识别 .ofd 文件）
if command -v update-mime-database >/dev/null 2>&1; then
    update-mime-database /usr/share/mime 2>/dev/null || true
fi
# 刷新图标缓存
if command -v gtk-update-icon-cache >/dev/null 2>&1; then
    gtk-update-icon-cache -q /usr/share/icons/hicolor 2>/dev/null || true
fi
echo "ofd2pdf 安装完成！"
echo "  - 双击 .ofd 文件可直接用本程序打开"
echo "  - 运行: ofd2pdf-gui  (图形界面)"
echo "  - 运行: ofd2pdf -h  (命令行帮助)"
EOF
chmod 0755 "$DIST/DEBIAN/postinst"

cat > "$DIST/DEBIAN/prerm" <<'EOF'
#!/bin/sh
set -e
# 卸载时清理 MIME 类型缓存
if command -v update-mime-database >/dev/null 2>&1; then
    update-mime-database /usr/share/mime 2>/dev/null || true
fi
if command -v gtk-update-icon-cache >/dev/null 2>&1; then
    gtk-update-icon-cache -q /usr/share/icons/hicolor 2>/dev/null || true
fi
EOF
chmod 0755 "$DIST/DEBIAN/prerm"

# 构建 .deb
OUT="dist/${NAME}_${VER}_${ARCH}.deb"
dpkg-deb --build --root-owner-group "$DIST" "$OUT"
echo
echo "==> 生成: $OUT"
ls -lh "$OUT"
echo
echo "==> 验证："
dpkg-deb -I "$OUT" | head -15
