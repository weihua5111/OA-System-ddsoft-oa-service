package org.flowengine.common.core.utils;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.Charset;

/**
 * 出站响应体的有界读取。
 */
public final class HttpBodyUtils {

    private HttpBodyUtils() {
    }

    /**
     * 最多读取 {@code maxBytes} 字节即停止，随后关闭流。
     *
     * <p>20261018-chenweihua：供「上游出错了，把错误信息回显给人看」这类场景使用。
     * 这类场景要的是前几百个字符，不是整个响应体。用
     * {@code BodyHandlers.ofString()} 或 {@code readAllBytes()} 都会先把整个响应读进堆，
     * 于是「截断后回显」这个保护形同虚设 —— 上游返回超大响应体就能把堆打满。</p>
     *
     * @param body      上游响应流，允许为 null
     * @param maxBytes  最多读取的字节数，非正数表示不读取
     * @param charset   解码字符集
     * @return 已解码的文本（超出部分被丢弃）
     */
    public static String readLimited(InputStream body, int maxBytes, Charset charset) {
        if (body == null || maxBytes <= 0) {
            closeQuietly(body);
            return "";
        }
        ByteArrayOutputStream buffer = new ByteArrayOutputStream(Math.min(maxBytes, 8192));
        byte[] chunk = new byte[4096];
        int remaining = maxBytes;
        try {
            while (remaining > 0) {
                int read = body.read(chunk, 0, Math.min(chunk.length, remaining));
                if (read < 0) {
                    break;
                }
                buffer.write(chunk, 0, read);
                remaining -= read;
            }
        } catch (IOException e) {
            // 读失败只影响错误信息的完整度，不影响调用方对「这次调用失败了」的判定
            buffer.writeBytes("[读取响应体失败]".getBytes(charset));
        } finally {
            closeQuietly(body);
        }
        return new String(buffer.toByteArray(), charset);
    }

    /**
     * 以字节为单位最多读取 {@code maxBytes} 字节，随后关闭流。
     *
     * <p>20261018-chenweihua：供「把上游文件下载下来落盘」这类场景使用。
     * 不设上限时，攻击者只要让服务端去下载一个大文件就能把磁盘写满。
     * 返回值最多为 {@code maxBytes + 1} 字节 —— 多读的那 1 字节用于判断「是否超限」，
     * 调用方拿到 {@code length() > maxBytes} 即应判定超限并放弃本次下载。</p>
     *
     * @param body     上游响应流，允许为 null
     * @param maxBytes 允许的最大字节数，非正数表示不读取
     * @return 读到的字节；超限时比 maxBytes 多 1 个字节
     */
    public static byte[] readLimitedBytes(InputStream body, int maxBytes) {
        if (body == null || maxBytes <= 0) {
            closeQuietly(body);
            return new byte[0];
        }
        int hardLimit = maxBytes + 1;
        ByteArrayOutputStream buffer = new ByteArrayOutputStream(Math.min(hardLimit, 8192));
        byte[] chunk = new byte[8192];
        int remaining = hardLimit;
        try {
            while (remaining > 0) {
                int read = body.read(chunk, 0, Math.min(chunk.length, remaining));
                if (read < 0) {
                    break;
                }
                buffer.write(chunk, 0, read);
                remaining -= read;
            }
        } catch (IOException e) {
            // 读失败返回已读到的部分，由调用方按「不完整」处理
            return buffer.toByteArray();
        } finally {
            closeQuietly(body);
        }
        return buffer.toByteArray();
    }

    private static void closeQuietly(InputStream body) {
        if (body == null) {
            return;
        }
        try {
            body.close();
        } catch (IOException ignored) {
            // 关闭失败无需处理
        }
    }
}
