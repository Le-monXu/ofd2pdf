#!/usr/bin/env bash
#==============================================================================
# ofd2pdf-env-check.sh
# 启动前环境检查：Java 版本、字体、依赖。
# 被 ofd2pdf.sh 和 ofd2pdf-gui.sh 包含（source）。
# 返回 0 = 检查通过，脚本继续执行
# 返回非 0 = 检查失败，已输出提示，调用者应 exit
#==============================================================================

# 最低 Java 主版本号
REQUIRED_JVM_MAJOR=11
JAVA_EXE=""

# ---------- 1. 查找 Java ----------
find_java() {
    # 优先使用 PATH 中的 java（最可能是有正确版本的）
    if command -v java >/dev/null 2>&1; then
        JAVA_EXE="$(command -v java)"
        return 0
    fi
    # 其次检查 JAVA_HOME
    if [[ -n "${JAVA_HOME:-}" && -x "$JAVA_HOME/bin/java" ]]; then
        JAVA_EXE="$JAVA_HOME/bin/java"
        return 0
    fi
    # 常见路径回退（LoongArch64 龙芯 / 通用 Linux）
    for j in \
        /usr/lib/jvm/*/bin/java \
        /opt/java/*/bin/java \
        /opt/loongnix-jdk*/bin/java \
        /opt/jdk*/bin/java \
        /usr/lib/jvm/java-*-openjdk*/bin/java
    do
        if [[ -x "$j" ]]; then
            JAVA_EXE="$j"
            return 0
        fi
    done
    return 1
}

# ---------- 2. 检测 Java 主版本 ----------
java_major_version() {
    local version_str
    version_str="$("$JAVA_EXE" -version 2>&1 | head -1)"
    # 兼容两种输出格式：
    #   openjdk version "17.0.3" 2022-04-22
    #   java version "1.8.0_332"
    #   openjdk 21.0.2 2024-01-18
    local major
    # 匹配 "X.Y" 格式（如 17.0 / 1.8 / 21.0）
    if [[ "$version_str" =~ \"([0-9]+)\.([0-9]+) ]]; then
        local v1="${BASH_REMATCH[1]}" v2="${BASH_REMATCH[2]}"
        # Java 1.x 格式（1.8 -> 8），其余直接取第一位
        if [[ "$v1" == "1" && "$v2" -ge 8 ]]; then
            major="$v2"
        else
            major="$v1"
        fi
    # 兜底匹配单独版本号
    elif [[ "$version_str" =~ \"([0-9]+) ]]; then
        major="${BASH_REMATCH[1]}"
    else
        major="0"
    fi
    echo "$major"
}

# ---------- 3. 检查 JNI（可选，用于检测完整的 JDK） ----------
has_java_home() {
    "$JAVA_EXE" -XshowSettings:properties -version 2>&1 \
        | grep -q "java.home"
}

# ---------- 4. 检测中文字体 ----------
check_fonts() {
    local font_count=0
    for dir in \
        /usr/share/fonts \
        /usr/share/fonts/truetype \
        /usr/share/fonts/truetype/wqy \
        /usr/share/fonts/opentype/noto \
        /usr/share/fonts/truetype/noto
    do
        if [[ -d "$dir" ]]; then
            ((font_count++)) 2>/dev/null || true
        fi
    done
    echo "$font_count"
}

# ---------- 5. TTY 判断（用于决定输出方式） ----------
is_tty() {
    [[ -t 1 ]]
}

# ---------- 6. Zenity / KDE-Dialog / Dialog 检测 ----------
gui_available() {
    command -v zenity >/dev/null 2>&1 && return 0
    command -v kdialog >/dev/null 2>&1 && return 0
    return 1
}

# ---------- 7. 主检查函数 ----------
run_checks() {
    local mode="$1"  # "cli" 或 "gui"
    local detail=""
    local found_java=false

    # --- 检查 1: 找 Java ---
    if find_java; then
        found_java=true
    else
        if [[ "$mode" == "gui" ]] && gui_available; then
            zenity --error --title="OFD 转 PDF - 启动失败" \
                --text="未找到 Java 运行环境！\n\n请先安装 Java 运行时（JRE 或 JDK）：\n\n  sudo apt install openjdk-17-jre\n\n或从以下网址下载安装：\nhttps://adoptium.net（选择 loongarch64）\n\n安装完成后重新运行本程序。" \
                --width=480 2>/dev/null || true
        else
            echo "✗ 错误：未找到 Java 运行环境！" >&2
            echo "" >&2
            echo "  请先安装 Java 运行时（JRE 或 JDK）：" >&2
            echo "    sudo apt install openjdk-17-jre" >&2
            echo "" >&2
            echo "  或从以下网址下载安装（选择 loongarch64）：" >&2
            echo "    https://adoptium.net" >&2
        fi
        return 1
    fi

    # --- 检查 2: 版本 ---
    local ver
    ver=$(java_major_version)
    if [[ "$ver" -lt "$REQUIRED_JVM_MAJOR" ]]; then
        if [[ "$mode" == "gui" ]] && gui_available; then
            zenity --error --title="OFD 转 PDF - Java 版本过低" \
                --text="当前 Java 版本过低（Java $ver）！\n\n本程序需要 Java ${REQUIRED_JVM_MAJOR} 或更高版本。\n\n当前版本: $($JAVA_EXE -version 2>&1 | head -1)\n\n建议解决方案：\n  1. 升级系统 Java：\n     sudo apt install openjdk-17-jre\n\n  2. 如果需要保留旧版 Java（业务依赖），\n     安装多个版本后通过 JAVA_HOME 切换：\n     sudo apt install openjdk-17-jdk\n     export JAVA_HOME=/usr/lib/jvm/java-17-openjdk-loongarch64\n\n当前 JAVA_HOME: ${JAVA_HOME:-（未设置）}" \
                --width=520 2>/dev/null || true
        else
            echo "✗ 错误：Java 版本过低！" >&2
            echo "" >&2
            echo "  当前 Java 版本: $ver" >&2
            echo "  需要版本: ${REQUIRED_JVM_MAJOR} 或更高" >&2
            echo "  当前 JAVA_HOME: ${JAVA_HOME:-（未设置）}" >&2
            echo "" >&2
            echo "  升级方案：" >&2
            echo "    sudo apt install openjdk-17-jre" >&2
            echo "" >&2
            echo "  多版本共存（切换 JAVA_HOME）：" >&2
            echo "    sudo apt install openjdk-17-jdk" >&2
            echo "    export JAVA_HOME=/usr/lib/jvm/java-17-openjdk-loongarch64" >&2
        fi
        return 1
    fi

    # --- 检查 3: JAVA_HOME 是否设置（JDK 建议） ---
    if [[ -z "${JAVA_HOME:-}" ]]; then
        local jh
        jh="$("$JAVA_EXE" -XshowSettings:properties -version 2>&1 \
            | grep "java.home" | head -1 | awk '{print $3}')"
        if [[ -n "$jh" ]]; then
            export JAVA_HOME="${jh%/*}"   # 从 java.home 推导 JAVA_HOME
        fi
    fi

    # --- 检查 4: 字体目录（软提示，不阻断） ---
    local fc
    fc=$(check_fonts)
    if [[ "$fc" -eq 0 ]]; then
        if [[ "$mode" == "gui" ]] && gui_available; then
            zenity --warning --title="OFD 转 PDF - 字体目录缺失提醒" \
                --text="未找到任何字体目录，中文可能显示为方块。\n\n建议安装中文字体：\n  sudo apt install fonts-noto-cjk fonts-wqy-zenhei\n\n继续运行..." \
                --width=440 2>/dev/null || true
        else
            echo "! 警告：未找到字体目录，中文可能显示为方块。" >&2
            echo "  安装字体：sudo apt install fonts-noto-cjk fonts-wqy-zenhei" >&2
        fi
    fi

    return 0
}
