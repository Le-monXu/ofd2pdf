# ofd2pdf — 龙芯 3A6000 + UOS 上的 OFD 转 PDF 工具

基于开源项目 [ofdrw/ofdrw](https://github.com/ofdrw/ofdrw) （Apache-2.0）开发，
提供**图形界面（GUI）** 与**命令行（CLI）** 两种使用方式，用于将国产版式文档
OFD（GB/T 33190-2016）转换为 PDF。

> 龙芯 3A6000 采用 LoongArch64 架构；UOS（统信桌面操作系统）基于 Linux。
> 本工具使用纯 Java 实现，打包后一次构建即可在 loongarch64 / amd64 / arm64
> 等任意支持 Java 11+ 的系统上直接运行，**无需在目标机器上重复编译**。

---

## 特性

| 能力 | 说明 |
|---|---|
| 单文件转换 | `ofd2pdf -i a.ofd -o a.pdf` |
| 批量递归 | `ofd2pdf -d ./ofds -O ./pdfs -r` |
| 图形界面 | 拖拽 OFD / 目录到窗口，进度条 + 日志实时显示 |
| 字体回退 | 自动扫描 UOS / Deepin / 通用 Linux 字体目录，解决中文方块字问题 |
| 跨架构 | 一份 fat-jar，amd64 / loongarch64 / arm64 同用 |
| 离线友好 | 可使用 `OFD2PDF_FONT_DIR` 环境变量指定额外字体目录 |

---

## 快速使用

### 1. 直接运行（已编译产物）

```bash
# 命令行：单文件
java -jar ofd2pdf-1.0.0-all.jar -i input.ofd -o output.pdf

# 命令行：批量
java -jar ofd2pdf-1.0.0-all.jar -d ./ofds -O ./pdfs -r

# 图形界面（UOS / Deepin 桌面）
java -jar ofd2pdf-1.0.0-all.jar          # 无参数 = 启动 GUI
java -jar ofd2pdf-1.0.0-all.jar --gui    # 显式启动 GUI
```

### 2. 使用启动脚本（推荐用于 UOS）

构建后会在 `dist/ofd2pdf-1.0.0/` 产生：

```
dist/ofd2pdf-1.0.0/
├── bin/
│   ├── ofd2pdf          # CLI 启动器
│   └── ofd2pdf-gui      # GUI 启动器
├── lib/
│   └── ofd2pdf-1.0.0-all.jar
└── docs/
    └── README.md
```

```bash
./bin/ofd2pdf -i input.ofd
./bin/ofd2pdf-gui
```

---

## 在 UOS / 龙芯 3A6000 上部署

### 方式 A：手动部署（最简单）

1. 在 x86_64 主机上构建：

    ```bash
    git clone <your-repo> ofd2pdf && cd ofd2pdf
    ./scripts/build.sh
    ```

2. 把 `dist/ofd2pdf-1.0.0/` 整个目录 scp 到 UOS 机器，例如 `/opt/ofd2pdf/`。

3. 确认 UOS 上已安装 JDK 11+：

    ```bash
    java -version
    # 若未安装：sudo apt install openjdk-17-jre   (UOS 基于 Debian)
    ```

4. 运行：

    ```bash
    /opt/ofd2pdf/bin/ofd2pdf-gui
    ```

5. （可选）创建桌面快捷方式：

    ```bash
    cat > ~/.local/share/applications/ofd2pdf.desktop <<'EOF'
    [Desktop Entry]
    Name=OFD 转 PDF
    Comment=基于 ofdrw 的 OFD → PDF 工具
    Exec=/opt/ofd2pdf/bin/ofd2pdf-gui
    Icon=application-pdf
    Type=Application
    Categories=Office;Utility;
    Terminal=false
    EOF
    update-desktop-database ~/.local/share/applications
    ```

### 方式 B：使用 .deb 包（推荐给运维）

1. 在 x86_64 / 龙芯 3A6000 主机上执行（默认打包为 `loongarch64`）：
    ```bash
    ./scripts/package-deb.sh                # 默认生成 loongarch64 包
    # 或显式指定架构：
    ./scripts/package-deb.sh loongarch64    # 龙芯 3A6000
    ./scripts/package-deb.sh amd64          # x86_64
    sudo dpkg -i dist/ofd2pdf_1.0.0_loongarch64.deb
    ```

2. 安装后可直接：

    ```bash
    ofd2pdf -i a.ofd       # CLI
    ofd2pdf-gui            # GUI
    ```

依赖：`openjdk-17-jre`（deb 包会自动声明依赖）。

### 方式 C：使用 jpackage 生成自包含安装包

适合在没有预装 JRE 的目标机器上分发。

```bash
./scripts/package-jpackage.sh loongarch64
# 产物: dist/ofd2pdf-1.0.0.deb  (含完整 JRE，约 80 MB)
```

注意：jpackage 必须在**与目标架构一致**的机器上运行；
要在 loongarch64 上构建 loongarch64 包，需要在 3A6000 上执行。

---

## 字体问题排查

UOS 默认包含「方正系列」「思源黑体」「文泉驿」等字体，**通常不需要额外安装**。
若转换后的 PDF 出现：

- **中文字符显示为方块** → 安装 `fonts-noto-cjk` / `fonts-wqy-microhei` / `fonts-wqy-zenhei`：

  ```bash
  sudo apt install fonts-noto-cjk fonts-wqy-zenhei
  ```

- **英文加粗** → 一般是 PDFBox 的字体子集回退方案；通常将字体目录加入 `OFD2PDF_FONT_DIR` 即可：

  ```bash
  export OFD2PDF_FONT_DIR=/usr/share/fonts/truetype/wqy
  ofd2pdf -i input.ofd
  ```

---

## 命令行参数

```
ofd2pdf - 基于 ofdrw 的 OFD 转 PDF 工具 (Loongson 3A6000 + UOS)

用法:
  ofd2pdf -i <input.ofd> [-o <output.pdf>]
  ofd2pdf -d <input-dir> [-O <output-dir>] [-r]
  ofd2pdf -h | --help
  ofd2pdf -v | --version
  ofd2pdf --gui

选项:
  -i, --input       输入 OFD 文件
  -o, --output      输出 PDF 文件（省略则输出到 OFD 同目录下 *.pdf）
  -d, --input-dir   输入目录，批量转换其中所有 *.ofd
  -O, --output-dir  批量模式下的输出目录（默认与输入目录相同）
  -r, --recursive   批量模式下递归子目录
  -h, --help        显示帮助
  -v, --version     显示版本
  --gui             强制启动图形界面

环境变量:
  OFD2PDF_FONT_DIR  额外字体目录（解决 Linux 缺少中文字体问题）
```

---

## 从源码构建

依赖：

| 工具 | 版本 |
|---|---|
| JDK | 11 及以上（构建用 11，运行时 11+） |
| Maven | 3.6 及以上 |
| 网络 | 首次需联网拉取 Maven 依赖（已默认配置 Aliyun 镜像） |

```bash
git clone https://github.com/<your-org>/ofd2pdf.git
cd ofd2pdf
./scripts/build.sh            # 在 x86_64 上交叉编译出的产物即可在龙芯上运行
```

> **为什么要 cross-compile？** Java 字节码是平台无关的，**只要不在源码里
> 使用 native 库**，fat-jar 在任何安装了兼容 JVM 的机器上都能运行。
> 龙芯 3A6000 对应的是 **LoongArch64**，目前龙芯官方和社区都提供了
> openjdk-loongarch64 / loongnix-jdk（如 Anolis 仓库），可使用
> `apt install openjdk-17-jre` 直接安装。

---

## 项目结构

```
ofd2pdf/
├── pom.xml
├── .mvn/jvm.config              # 离线沙箱下使用的 JVM 代理设置
├── .mvn-settings.xml            # Aliyun Maven 镜像 + HTTP 代理（沙箱用）
├── src/
│   ├── main/java/io/github/ofd2pdf/
│   │   ├── App.java             # 入口：分发 GUI / CLI
│   │   ├── core/
│   │   │   ├── OfdToPdfConverter.java   # 核心转换引擎
│   │   │   ├── ConvertException.java
│   │   │   └── FontBootstrap.java       # 字体目录注册
│   │   ├── cli/CliRunner.java
│   │   └── gui/MainFrame.java
│   └── test/java/.../core/OfdToPdfConverterTest.java
├── scripts/
│   ├── build.sh                 # 一键构建 + 组装 dist/
│   ├── ofd2pdf.sh               # CLI 启动器
│   ├── ofd2pdf-gui.sh           # GUI 启动器
│   ├── package-deb.sh           # 生成 .deb
│   └── package-jpackage.sh      # jpackage 自包含包
└── deb/                         # .deb 控制文件
```

---

## 许可

- 本项目代码遵循 **Apache License 2.0**。
- 依赖的核心库 [ofdrw/ofdrw](https://github.com/ofdrw/ofdrw) 同样遵循 Apache-2.0。
- 发布时请保留 LICENSE 与 NOTICE 文件（已在 `dist/` 中）。

---

## 致谢

- 核心 OFD 解析与 PDF 导出：[ofdrw/ofdrw](https://github.com/ofdrw/ofdrw)
- PDF 生成：[Apache PDFBox](https://pdfbox.apache.org/)
