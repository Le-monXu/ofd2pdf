#!/usr/bin/env bash
# 在 x86_64 / LoongArch64 主机上一键构建 ofd2pdf。
#
# 用法：
#   ./scripts/build.sh                # 默认构建（使用 Aliyun Maven 镜像）
#   ./scripts/build.sh --no-proxy     # 不使用代理/镜像
#
# 产物：
#   target/ofd2pdf-1.0.0-all.jar      # 可直接运行的 fat-jar
#   dist/ofd2pdf-1.0.0/               # 拷贝到本地的发布目录
set -euo pipefail
cd "$(dirname "$0")/.."

USE_PROXY=1
for arg in "$@"; do
  case "$arg" in
    --no-proxy) USE_PROXY=0 ;;
  esac
done

MVN_OPTS=(-B -DskipTests package)
if [[ $USE_PROXY -eq 1 ]]; then
  if [[ -f .mvn-settings.xml ]]; then
    MVN_OPTS+=(-s .mvn-settings.xml)
  fi
fi

echo "==> mvn ${MVN_OPTS[*]}"
mvn "${MVN_OPTS[@]}"

JAR="target/ofd2pdf-1.0.0-all.jar"
[[ -f $JAR ]] || { echo "✗ 构建产物不存在: $JAR"; exit 1; }

# 组装发布目录
DIST="dist/ofd2pdf-1.0.0"
rm -rf "$DIST"
mkdir -p "$DIST/lib" "$DIST/bin" "$DIST/docs"
cp "$JAR" "$DIST/lib/"
cp scripts/ofd2pdf.sh "$DIST/bin/ofd2pdf"
cp scripts/ofd2pdf-gui.sh "$DIST/bin/ofd2pdf-gui"
cp README.md "$DIST/docs/"
chmod +x "$DIST/bin/"*

echo
echo "==> 发布目录: $DIST"
ls -la "$DIST/bin/" "$DIST/lib/"
echo
echo "==> 测试运行："
"$DIST/bin/ofd2pdf" -h
