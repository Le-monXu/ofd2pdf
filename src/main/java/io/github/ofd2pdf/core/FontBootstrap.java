package io.github.ofd2pdf.core;

import org.ofdrw.converter.FontLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 字体引导器：在程序启动时把系统中所有可用的中文字体目录注册到
 * {@link FontLoader}，避免在 UOS / Linux 服务器上因缺少中文字体导致
 * OFD 转 PDF 出现“方块字”或加粗异常。
 *
 * <p>字体加载顺序（先找到先用）：
 * <ol>
 *   <li>环境变量 {@code OFD2PDF_FONT_DIR} 指定的目录；</li>
 *   <li>UOS / Deepin 常见字体目录（/usr/share/fonts/truetype/dejavu 等）；</li>
 *   <li>{@code $JAVA_HOME/jre/lib/fonts}（JRE 自带字体）；</li>
 *   <li>用户家目录 {@code ~/.local/share/fonts}、{@code ~/.fonts}。</li>
 * </ol>
 */
public final class FontBootstrap {

    private static final Logger log = LoggerFactory.getLogger(FontBootstrap.class);

    private static volatile boolean initialized = false;

    private FontBootstrap() {}

    /**
     * 扫描并注册字体。重复调用仅执行一次。
     */
    public static synchronized void init() {
        if (initialized) {
            return;
        }
        initialized = true;

        Set<File> dirs = new LinkedHashSet<>();

        String envDir = System.getenv("OFD2PDF_FONT_DIR");
        if (envDir != null && !envDir.isEmpty()) {
            dirs.add(new File(envDir));
        }

        // UOS / Deepin / 通用 Linux 常见字体目录
        String[] candidates = {
                "/usr/share/fonts",
                "/usr/share/fonts/truetype",
                "/usr/share/fonts/truetype/dejavu",
                "/usr/share/fonts/truetype/wqy",
                "/usr/share/fonts/opentype/noto",
                "/usr/share/fonts/truetype/noto",
                "/usr/local/share/fonts",
        };
        for (String p : candidates) {
            File f = new File(p);
            if (f.isDirectory()) {
                dirs.add(f);
            }
        }

        // JRE 自带字体（多语言 fallback）
        String javaHome = System.getProperty("java.home");
        if (javaHome != null) {
            for (String sub : Arrays.asList("lib/fonts", "jre/lib/fonts")) {
                File f = new File(javaHome, sub);
                if (f.isDirectory()) {
                    dirs.add(f);
                }
            }
        }

        // 用户字体目录
        String home = System.getProperty("user.home");
        if (home != null) {
            for (String sub : Arrays.asList(".local/share/fonts", ".fonts")) {
                File f = new File(home, sub);
                if (f.isDirectory()) {
                    dirs.add(f);
                }
            }
        }

        if (dirs.isEmpty()) {
            log.warn("未发现任何可用的系统字体目录，可能影响中文字符显示");
            return;
        }

        FontLoader loader = FontLoader.getInstance();
        int totalFiles = 0;
        for (File dir : dirs) {
            try {
                int before = totalFiles;
                loader.scanFontDir(dir);
                log.info("已注册字体目录: {}", dir.getAbsolutePath());
                totalFiles = before;
            } catch (Throwable t) {
                log.warn("扫描字体目录失败: {} ({})", dir, t.getMessage());
            }
        }
        log.info("字体初始化完成，共扫描 {} 个目录", dirs.size());
    }

    /**
     * 仅用于诊断：返回当前进程可见的字体目录列表（不修改状态）。
     */
    public static List<Path> candidateDirs() {
        List<Path> out = new ArrayList<>();
        String envDir = System.getenv("OFD2PDF_FONT_DIR");
        if (envDir != null && !envDir.isEmpty()) {
            out.add(Paths.get(envDir));
        }
        for (String p : new String[]{
                "/usr/share/fonts",
                "/usr/share/fonts/truetype",
                "/usr/share/fonts/truetype/dejavu",
                "/usr/share/fonts/truetype/wqy",
                "/usr/share/fonts/opentype/noto",
                "/usr/share/fonts/truetype/noto",
        }) {
            Path pp = Paths.get(p);
            if (Files.isDirectory(pp)) {
                out.add(pp);
            }
        }
        return out;
    }
}
