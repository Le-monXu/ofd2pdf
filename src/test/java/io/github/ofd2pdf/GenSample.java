package io.github.ofd2pdf;

import org.ofdrw.layout.OFDDoc;
import org.ofdrw.layout.element.Paragraph;
import org.ofdrw.layout.element.Span;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/** 用于生成一个带中文的 OFD 样本，便于人工测试转换效果。 */
public class GenSample {
    public static void main(String[] args) throws Exception {
        Path out = args.length > 0 ? Paths.get(args[0]) : Paths.get("sample_cn.ofd");
        try (OFDDoc doc = new OFDDoc(out)) {
            Paragraph p = new Paragraph();
            p.add(new Span("OFD 转 PDF 测试 - 龙芯 3A6000 + UOS"));
            doc.add(p);

            Paragraph p2 = new Paragraph();
            p2.add(new Span("这是一段中文文本，用于验证字体回退是否生效。" +
                    "如果 UOS 上没有正确的中文字体，可能会出现方块或加粗。"));
            doc.add(p2);

            Paragraph p3 = new Paragraph();
            p3.add(new Span("OFD Reader & Writer (Apache 2.0)"));
            doc.add(p3);
        }
        System.out.println("生成: " + out.toAbsolutePath() + " (" + Files.size(out) + " bytes)");
    }
}
