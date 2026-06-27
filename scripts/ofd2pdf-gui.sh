#!/usr/bin/env bash
# ofd2pdf 图形界面启动器
#
# 启动前会检查：
#   - Java 是否安装（未安装则弹出 zenity 对话框）
#   - Java 版本是否 >= 11（版本过低则弹出对话框）
#   - 字体目录是否存在（缺失仅警告，不阻断）
set -euo pipefail
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"
JAR="$ROOT_DIR/lib/ofd2pdf-1.0.0-all.jar"
[[ -f "$JAR" ]] || { echo "✗ 找不到 jar: $JAR" >&2; exit 1; }

# 包含环境检查脚本（与启动器同目录）
source "$(dirname "${BASH_SOURCE[0]}")/ofd2pdf-env-check.sh"

# GUI 模式检查（失败时弹出图形对话框）
if ! run_checks gui; then
    exit 1
fi

exec "$JAVA_EXE" \
    -Dorg.slf4j.simpleLogger.defaultLogLevel=warn \
    -Dfile.encoding=UTF-8 \
    -jar "$JAR" --gui "$@"
