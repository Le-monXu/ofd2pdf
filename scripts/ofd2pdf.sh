#!/usr/bin/env bash
# ofd2pdf 命令行启动器（支持 GUI 弹窗提示）
#
# 优先级：
#   1. $JAVA_HOME/bin/java
#   2. PATH 中的 java
#   3. 常见 JDK 安装路径
#
# 启动前会检查：
#   - Java 是否安装
#   - Java 版本是否 >= 11
#   - 字体目录是否存在（软提示）
set -euo pipefail
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"
JAR="$ROOT_DIR/lib/ofd2pdf-1.0.0-all.jar"
[[ -f "$JAR" ]] || { echo "✗ 找不到 jar: $JAR" >&2; exit 1; }

# 包含环境检查脚本（与启动器同目录）
source "$(dirname "${BASH_SOURCE[0]}")/ofd2pdf-env-check.sh"

# 运行检查（gui 模式会弹出 zenity 对话框）
if ! run_checks cli; then
    exit 1
fi

# 抑制 PDFBox 的非关键告警，不影响功能
exec "$JAVA_EXE" \
    -Dorg.slf4j.simpleLogger.defaultLogLevel=warn \
    -Dfile.encoding=UTF-8 \
    -jar "$JAR" "$@"
