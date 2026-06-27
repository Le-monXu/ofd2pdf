package io.github.ofd2pdf;

import io.github.ofd2pdf.cli.CliRunner;
import io.github.ofd2pdf.core.FontBootstrap;
import io.github.ofd2pdf.gui.MainFrame;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/**
 * 应用入口。
 *
 * <p>参数判定逻辑：
 * <ul>
 *   <li>无任何参数 → 启动 GUI（空窗口）；</li>
 *   <li>{@code --gui} → 强制启动 GUI；</li>
 *   <li>OFD 文件路径（如双击 .ofd 文件关联启动） → 启动 GUI 并预加载这些文件；</li>
 *   <li>CLI 参数（{@code -i / -d / -h / -v} 等） → 走命令行。</li>
 * </ul>
 */
public final class App {

    private App() {}

    public static void main(String[] args) {
        FontBootstrap.init();

        // 分离 CLI 参数和文件路径
        List<String> cliArgs = new ArrayList<>();
        List<Path> filePaths = new ArrayList<>();

        for (String arg : args) {
            if (arg.startsWith("-")) {
                cliArgs.add(arg);
            } else {
                // 可能是 OFD 文件路径（由桌面环境传入）
                filePaths.add(Paths.get(arg));
            }
        }

        if (cliArgs.isEmpty() || cliArgs.contains("--gui")) {
            // GUI 模式（普通启动或文件关联启动）
            Path[] initFiles = filePaths.isEmpty() ? null
                    : filePaths.toArray(new Path[0]);
            MainFrame.launch(initFiles);
        } else {
            // 命令行模式
            int code = new CliRunner().run(args);
            System.exit(code);
        }
    }
}
