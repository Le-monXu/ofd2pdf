package io.github.ofd2pdf.core;

import io.github.ofd2pdf.GenSample;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 核心转换引擎的单元测试。
 *
 * <p>使用 ofdrw 自身 API 生成一个最小的 OFD，然后转换为 PDF。
 */
class OfdToPdfConverterTest {

    @Test
    void convertSimpleOfd() throws Exception {
        Path tmp = Files.createTempDirectory("ofd2pdf-test-");
        Path ofd = tmp.resolve("input.ofd");
        Path pdf = tmp.resolve("input.pdf");

        // 生成一个简单 OFD（用 ofdrw layout）
        GenSample.main(new String[]{ofd.toString()});

        // 转换
        OfdToPdfConverter converter = new OfdToPdfConverter();
        converter.convert(ofd, pdf);

        assertTrue(Files.exists(pdf), "PDF 文件应已生成: " + pdf);
        assertTrue(Files.size(pdf) > 100, "PDF 文件大小应 > 100 字节");

        // 文件头检查
        byte[] head = Files.readAllBytes(pdf);
        String sig = new String(head, 0, 4);
        assertEquals("%PDF", sig, "应为合法 PDF 文件");
    }

    @Test
    void missingFileThrows() {
        Path missing = Paths.get("/tmp/ofd2pdf-this-should-not-exist-" + System.nanoTime() + ".ofd");
        OfdToPdfConverter converter = new OfdToPdfConverter();
        assertThrows(ConvertException.class, () -> converter.convert(missing, missing));
    }

    @Test
    void fontBootstrapIsIdempotent() {
        FontBootstrap.init();
        FontBootstrap.init(); // 二次调用不能抛异常
        assertFalse(FontBootstrap.candidateDirs().isEmpty(), "应能发现至少一个候选字体目录");
    }

    @Test
    void progressCallbackInvoked() throws Exception {
        Path tmp = Files.createTempDirectory("ofd2pdf-prog-");
        Path ofd = tmp.resolve("p.ofd");
        Path pdf = tmp.resolve("p.pdf");
        GenSample.main(new String[]{ofd.toString()});

        int[] callCount = {0};
        int[] lastPercent = {-1};
        new OfdToPdfConverter().convert(ofd, pdf, (percent, msg) -> {
            callCount[0]++;
            lastPercent[0] = percent;
        });
        assertTrue(callCount[0] >= 1, "进度回调至少应被调用一次");
        assertEquals(100, lastPercent[0], "最后一次回调应为 100%");
    }

    @Test
    void createOutputDirAutomatically(@org.junit.jupiter.api.io.TempDir Path tmp) throws Exception {
        Path ofd = tmp.resolve("in.ofd");
        GenSample.main(new String[]{ofd.toString()});
        Path nested = tmp.resolve("a/b/c/out.pdf");
        new OfdToPdfConverter().convert(ofd, nested);
        assertTrue(Files.exists(nested), "应当自动创建多级不存在的输出目录");
    }
}
