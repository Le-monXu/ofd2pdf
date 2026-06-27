package io.github.ofd2pdf.cli;

import io.github.ofd2pdf.core.ConvertException;
import io.github.ofd2pdf.core.FontBootstrap;
import io.github.ofd2pdf.core.OfdToPdfConverter;
import io.github.ofd2pdf.core.OfdToPdfConverter.ProgressCallback;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 命令行入口。
 *
 * <p>支持的用法：
 * <pre>
 *   ofd2pdf -i input.ofd                       # 输出 input.pdf
 *   ofd2pdf -i input.ofd -o output.pdf
 *   ofd2pdf -d ./ofds -o ./pdfs                # 批量：目录下所有 .ofd → 同名 .pdf
 *   ofd2pdf -d ./ofds -o ./pdfs -r             # 批量并递归子目录
 *   ofd2pdf -h | --help
 *   ofd2pdf -v | --version
 * </pre>
 */
public class CliRunner {

    private static final Logger log = LoggerFactory.getLogger(CliRunner.class);

    private final PrintStream out;
    private final PrintStream err;

    public CliRunner() {
        this(System.out, System.err);
    }

    public CliRunner(PrintStream out, PrintStream err) {
        this.out = out;
        this.err = err;
    }

    /**
     * 解析并执行 CLI 命令。
     *
     * @return 进程退出码（0 成功，非 0 失败）
     */
    public int run(String[] args) {
        if (args == null || args.length == 0) {
            printHelp();
            return 0;
        }

        Path input = null;
        Path output = null;
        Path inputDir = null;
        Path outputDir = null;
        boolean recursive = false;

        for (int i = 0; i < args.length; i++) {
            String a = args[i];
            switch (a) {
                case "-h":
                case "--help":
                    printHelp();
                    return 0;
                case "-v":
                case "--version":
                    printVersion();
                    return 0;
                case "-i":
                case "--input":
                    input = requireArg(args, ++i, a);
                    break;
                case "-o":
                case "--output":
                    output = requireArg(args, ++i, a);
                    break;
                case "-d":
                case "--input-dir":
                    inputDir = requireArg(args, ++i, a);
                    break;
                case "-O":
                case "--output-dir":
                    outputDir = requireArg(args, ++i, a);
                    break;
                case "-r":
                case "--recursive":
                    recursive = true;
                    break;
                default:
                    err.println("未知参数: " + a);
                    printHelp();
                    return 2;
            }
        }

        FontBootstrap.init();

        try {
            OfdToPdfConverter conv = new OfdToPdfConverter();

            if (input != null) {
                Path pdf = (output != null)
                        ? output
                        : deriveSibling(input, ".pdf");
                convertOne(conv, input, pdf);
                return 0;
            }

            if (inputDir != null) {
                if (!Files.isDirectory(inputDir)) {
                    err.println("输入目录不存在: " + inputDir);
                    return 1;
                }
                Path baseOut = (outputDir != null) ? outputDir : inputDir;
                final List<Path> ofds = new ArrayList<>();
                collectOfd(inputDir, recursive, ofds);
                if (ofds.isEmpty()) {
                    out.println("目录中没有 OFD 文件: " + inputDir);
                    return 0;
                }
                AtomicInteger ok = new AtomicInteger();
                AtomicInteger fail = new AtomicInteger();
                for (Path ofd : ofds) {
                    Path rel = inputDir.relativize(ofd);
                    Path target = baseOut.resolve(rel).toString().endsWith(".ofd")
                            ? baseOut.resolve(rel)
                            : baseOut.resolve(rel);
                    // 替换扩展名
                    String name = rel.getFileName().toString();
                    String pdfName = name.substring(0, name.length() - 4) + ".pdf";
                    Path pdf = target.resolveSibling(pdfName);
                    try {
                        convertOne(conv, ofd, pdf);
                        ok.incrementAndGet();
                    } catch (ConvertException e) {
                        fail.incrementAndGet();
                        err.println("✗ 失败: " + ofd + " — " + e.getMessage());
                    }
                }
                out.println();
                out.println("=== 批量转换完成 ===");
                out.println("成功: " + ok.get() + "    失败: " + fail.get() + "    总计: " + ofds.size());
                return fail.get() == 0 ? 0 : 1;
            }

            err.println("必须指定 -i <input.ofd> 或 -d <input-dir>");
            printHelp();
            return 2;
        } catch (ConvertException e) {
            err.println("✗ 转换失败: " + e.getMessage());
            if (log.isDebugEnabled()) {
                e.printStackTrace(err);
            }
            return 1;
        } catch (java.io.IOException e) {
            err.println("✗ IO 错误: " + e.getMessage());
            return 1;
        }
    }

    private void convertOne(OfdToPdfConverter conv, Path ofd, Path pdf) throws ConvertException {
        out.println("→ " + ofd);
        conv.convert(ofd, pdf, (percent, msg) -> {
            if (msg != null) {
                out.printf("  [%3d%%] %s%n", percent, msg);
            }
        });
        out.println("✓ 已生成: " + pdf.toAbsolutePath());
    }

    private static Path deriveSibling(Path input, String newExt) {
        String fn = input.getFileName().toString();
        int dot = fn.lastIndexOf('.');
        String base = (dot < 0) ? fn : fn.substring(0, dot);
        return input.getParent().resolve(base + newExt);
    }

    private static void collectOfd(Path dir, boolean recursive, List<Path> sink) throws java.io.IOException {
        try (var stream = Files.walk(dir, recursive ? Integer.MAX_VALUE : 1)) {
            stream
                    .filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".ofd"))
                    .forEach(sink::add);
        }
    }

    private static Path requireArg(String[] args, int idx, String opt) {
        if (idx >= args.length) {
            throw new IllegalArgumentException("参数 " + opt + " 缺少值");
        }
        return Paths.get(args[idx]);
    }

    private void printHelp() {
        out.println("ofd2pdf - 基于 ofdrw 的 OFD 转 PDF 工具 (Loongson 3A6000 + UOS)");
        out.println();
        out.println("用法:");
        out.println("  ofd2pdf -i <input.ofd> [-o <output.pdf>]");
        out.println("  ofd2pdf -d <input-dir> [-O <output-dir>] [-r]");
        out.println("  ofd2pdf -h | --help");
        out.println("  ofd2pdf -v | --version");
        out.println();
        out.println("选项:");
        out.println("  -i, --input       输入 OFD 文件");
        out.println("  -o, --output      输出 PDF 文件（省略则输出到 OFD 同目录下 *.pdf）");
        out.println("  -d, --input-dir   输入目录，批量转换其中所有 *.ofd");
        out.println("  -O, --output-dir  批量模式下的输出目录（默认与输入目录相同）");
        out.println("  -r, --recursive   批量模式下递归子目录");
        out.println("  -h, --help        显示帮助");
        out.println("  -v, --version     显示版本");
        out.println();
        out.println("环境变量:");
        out.println("  OFD2PDF_FONT_DIR  额外字体目录（解决 Linux 缺少中文字体问题）");
    }

    private void printVersion() {
        String v = CliRunner.class.getPackage().getImplementationVersion();
        out.println("ofd2pdf " + (v == null ? "1.0.0" : v));
        out.println("  ofdrw-converter : " + org.ofdrw.converter.ConvertHelper.class.getPackage().getImplementationVersion());
        out.println("  Java            : " + System.getProperty("java.version"));
        out.println("  OS              : " + System.getProperty("os.name") + " " + System.getProperty("os.arch"));
    }

    public static void main(String[] args) {
        // 在终端里禁用 slf4j-simple 的彩色干扰
        System.setProperty("org.slf4j.simpleLogger.defaultLogLevel", "warn");
        int code = new CliRunner().run(args);
        System.exit(code);
    }
}
