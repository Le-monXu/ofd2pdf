package io.github.ofd2pdf.core;

import org.ofdrw.converter.GeneralConvertException;
import org.ofdrw.converter.export.PDFExporterPDFBox;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;

/**
 * OFD 转 PDF 核心引擎。
 *
 * <p>该类对 {@link org.ofdrw.converter.export.PDFExporterPDFBox} 进行了薄包装，
 * 主要职责：
 * <ul>
 *   <li>校验输入输出文件；</li>
 *   <li>统一异常类型（{@link ConvertException}）；</li>
 *   <li>对外暴露简单的同步 / 带进度回调的异步接口。</li>
 * </ul>
 *
 * <p>本类线程安全，可在 SwingWorker / 线程池中调用。
 */
public class OfdToPdfConverter {

    private static final Logger log = LoggerFactory.getLogger(OfdToPdfConverter.class);

    /** 默认导出 PDF 的页面渲染质量（DPI）。 */
    public static final int DEFAULT_PPM = 15;

    /**
     * 同步执行 OFD → PDF 转换。
     *
     * @param ofdPath  输入的 OFD 文件路径（必须存在且为文件）
     * @param pdfPath  输出的 PDF 文件路径（父目录不存在会自动创建）
     * @throws ConvertException 转换过程中发生错误
     */
    public void convert(Path ofdPath, Path pdfPath) throws ConvertException {
        convert(ofdPath, pdfPath, null);
    }

    /**
     * 带进度回调的 OFD → PDF 转换。
     *
     * <p>进度回调可为空；传入时将收到 0~100 的整数百分比。
     *
     * @param ofdPath    输入的 OFD 文件
     * @param pdfPath    输出的 PDF 文件
     * @param onProgress 进度回调（可空），参数为 0~100 的整数
     * @throws ConvertException 转换过程中发生错误
     */
    public void convert(Path ofdPath, Path pdfPath, ProgressCallback onProgress)
            throws ConvertException {
        Objects.requireNonNull(ofdPath, "ofdPath");
        Objects.requireNonNull(pdfPath, "pdfPath");

        if (!Files.exists(ofdPath) || !Files.isRegularFile(ofdPath)) {
            throw new ConvertException("输入文件不存在或不是普通文件: " + ofdPath);
        }

        // 准备输出目录
        Path parent = pdfPath.toAbsolutePath().getParent();
        if (parent != null && !Files.exists(parent)) {
            try {
                Files.createDirectories(parent);
            } catch (IOException e) {
                throw new ConvertException("无法创建输出目录: " + parent, e);
            }
        }

        long start = System.currentTimeMillis();
        log.info("开始转换: {} -> {}", ofdPath, pdfPath);

        try (PDFExporterPDFBox exporter = new PDFExporterPDFBox(ofdPath, pdfPath)) {
            if (onProgress != null) {
                onProgress.onProgress(5, "已读取 OFD 文档");
            }
            exporter.export();
            if (onProgress != null) {
                onProgress.onProgress(100, "转换完成");
            }
        } catch (GeneralConvertException e) {
            throw new ConvertException(
                    "OFD 转换失败: " + e.getMessage() +
                            "（提示：请检查源文件是否完整，或在系统/UOS 中安装相应中文字体）", e);
        } catch (IOException e) {
            throw new ConvertException("IO 错误: " + e.getMessage(), e);
        } catch (RuntimeException e) {
            throw new ConvertException("转换过程中发生未预期错误: " + e.getMessage(), e);
        }

        long cost = System.currentTimeMillis() - start;
        log.info("转换完成: {} ({} ms)", pdfPath, cost);
    }

    /**
     * 进度回调接口。
     */
    @FunctionalInterface
    public interface ProgressCallback {
        /**
         * @param percent 0~100 的整数
         * @param message 状态描述（可空）
         */
        void onProgress(int percent, String message);
    }
}
