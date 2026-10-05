package org.flowengine.filemanager.domain.service.filemanager;

import java.io.InputStream;
import java.io.OutputStream;
import java.util.List;

/**
 * 20261005-chenweihua：文件存储端口（存储抽象）。
 *
 * <p>意图：把「文件字节落到哪里、从哪里读、如何判定存在」收敛为一组稳定的领域能力，
 * 业务代码只依赖本接口，不感知本地磁盘 / 对象存储（S3、MinIO 等）的差异。
 * 默认实现为本地磁盘 {@code LocalFileStorage}，可切换为 {@code S3FileStorage}，调用方零改动。</p>
 *
 * <p>路径约定：统一使用以 {@code /} 分隔的字符串路径。本地实现下即绝对物理路径；
 * 对象存储实现下为对象键（key）。</p>
 *
 * @author chenweihua
 * @since 2026-10-05
 */
public interface FileStorage {

    /**
     * 20261005-chenweihua：文件管理模块的存储命名空间。
     */
    String MODULE_FILEMANAGER = "filemanager";

    /**
     * 20261005-chenweihua：存储根标识（本地为根目录，对象存储为 bucket 根），末尾统一带 /。
     */
    String basePath();

    /**
     * 20261005-chenweihua：按模块 + 年月获取存储目录（末尾带 /），并确保目录已存在。
     */
    String ensureDirectory(String module);

    /**
     * 20261005-chenweihua：拼接模块下的文件落盘路径（不创建文件）。
     */
    String buildFilePath(String module, String fileName);

    /**
     * 20261005-chenweihua：拼接模块下的文件相对路径（用于数据库 file_href 存储）。
     */
    String buildRelativePath(String module, String fileName);

    /**
     * 20261005-chenweihua：写入字节流到目标路径（覆盖写），自动创建父目录。
     *
     * @param source   输入流，由调用方负责关闭
     * @param fullPath 目标路径
     */
    void write(InputStream source, String fullPath);

    /**
     * 20261005-chenweihua：写入字节数组到目标路径（覆盖写），自动创建父目录。
     */
    void writeBytes(byte[] data, String fullPath);

    /**
     * 20261005-chenweihua：打开目标路径的输出流（覆盖写），调用方负责关闭；父目录不存在时自动创建。
     * 适用于大文件顺序写出（分片合并），避免整体驻留内存。
     */
    OutputStream openOutputStream(String fullPath);

    /**
     * 20261005-chenweihua：读取文件为输入流，调用方负责关闭；文件不存在抛 {@link java.io.UncheckedIOException}。
     */
    InputStream open(String fullPath);

    /**
     * 20261005-chenweihua：判断目标路径对应的文件是否存在。
     */
    boolean exists(String fullPath);

    /**
     * 20261005-chenweihua：判断目标路径是否为普通文件（存在且非目录）。
     */
    boolean isFile(String fullPath);

    /**
     * 20261005-chenweihua：判断目标路径是否为目录。
     */
    boolean isDirectory(String fullPath);

    /**
     * 20261005-chenweihua：获取文件字节长度，不存在返回 0。
     */
    long size(String fullPath);

    /**
     * 20261005-chenweihua：删除文件；成功或文件本就不存在均返回 true。
     */
    boolean delete(String fullPath);

    /**
     * 20261005-chenweihua：确保目录存在（含多级）。
     */
    void ensureDir(String dirPath);

    /**
     * 20261005-chenweihua：列出目录下的文件名（不含子目录），目录不存在返回空列表。
     */
    List<String> list(String dirPath);

    /**
     * 20261005-chenweihua：解析文件物理绝对路径，规则与既有 FileExistsUtils 保持一致：
     * filePath 为存在的绝对路径则直接采用；否则按 fileHref（下载 URL / 绝对路径 / 相对路径）
     * 基于存储根反推。返回 null 表示无法解析或文件不存在。
     */
    String resolvePhysicalPath(String filePath, String fileHref);

    /**
     * 20261005-chenweihua：判断文件（按 filePath / fileHref）物理文件是否存在。
     */
    boolean physicalFileExists(String filePath, String fileHref);

    /**
     * 20261005-chenweihua：拼接存储根与相对路径，统一使用 / 分隔。
     */
    String join(String basePath, String relativePath);
}
