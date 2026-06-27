package io.github.ofd2pdf.core;

/**
 * OFD 转 PDF 过程中所有错误的统一异常。
 *
 * <p>CLI / GUI 应当捕获此异常并向用户展示 {@link #getMessage()}。
 */
public class ConvertException extends Exception {

    private static final long serialVersionUID = 1L;

    public ConvertException(String message) {
        super(message);
    }

    public ConvertException(String message, Throwable cause) {
        super(message, cause);
    }
}
