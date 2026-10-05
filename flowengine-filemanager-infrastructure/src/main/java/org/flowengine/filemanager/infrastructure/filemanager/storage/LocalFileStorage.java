package org.flowengine.filemanager.infrastructure.filemanager.storage;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.utils.FileStorageUtils;
import org.flowengine.filemanager.domain.service.filemanager.FileStorage;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.io.File;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

/**
 * 20261005-chenweihua：本地磁盘存储实现（FileStorage 默认适配器）。
 *
 * <p>意图：把现有分散在各处的本地磁盘读写收敛到本类，行为与迁移前完全一致——
 * 路径规则仍由 {@link FileStorageUtils} 决定，物理存在性判定仍沿用原
 * FileExistsUtils 的规则（filePath 绝对路径优先、fileHref 按下载 URL/相对路径反推）。</p>
 *
 * <p>启用条件：{@code flowengine.file.storage.type} 缺省或为 {@code local} 时生效。</p>
 *
 * @author chenweihua
 * @since 2026-10-05
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "flowengine.file.storage.type", havingValue = "local", matchIfMissing = true)
public class LocalFileStorage implements FileStorage {

    /** 下载 URL 前缀：/fe/file/download/{yearMonth}/{fileName}，与下载控制器映射保持一对一。 */
    private static final String DOWNLOAD_PREFIX = "/fe/file/download/";

    @Override
    public String basePath() {
        return FileStorageUtils.getBasePath();
    }

    @Override
    public String ensureDirectory(String module) {
        return FileStorageUtils.ensureDirectory(module);
    }

    @Override
    public String buildFilePath(String module, String fileName) {
        return FileStorageUtils.buildFilePath(module, fileName);
    }

    @Override
    public String buildRelativePath(String module, String fileName) {
        return FileStorageUtils.buildRelativePath(module, fileName);
    }

    @Override
    public void write(InputStream source, String fullPath) {
        Path target = Paths.get(fullPath);
        ensureParent(target);
        try {
            Files.copy(source, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new UncheckedIOException("写入文件失败: " + fullPath, e);
        }
    }

    @Override
    public void writeBytes(byte[] data, String fullPath) {
        Path target = Paths.get(fullPath);
        ensureParent(target);
        try {
            Files.write(target, data);
        } catch (IOException e) {
            throw new UncheckedIOException("写入文件失败: " + fullPath, e);
        }
    }

    @Override
    public OutputStream openOutputStream(String fullPath) {
        Path target = Paths.get(fullPath);
        ensureParent(target);
        try {
            return Files.newOutputStream(target);
        } catch (IOException e) {
            throw new UncheckedIOException("打开输出流失败: " + fullPath, e);
        }
    }

    @Override
    public InputStream open(String fullPath) {
        try {
            return Files.newInputStream(Paths.get(fullPath));
        } catch (IOException e) {
            throw new UncheckedIOException("读取文件失败: " + fullPath, e);
        }
    }

    @Override
    public boolean exists(String fullPath) {
        return fullPath != null && new File(fullPath).exists();
    }

    @Override
    public boolean isFile(String fullPath) {
        return fullPath != null && new File(fullPath).isFile();
    }

    @Override
    public boolean isDirectory(String fullPath) {
        return fullPath != null && new File(fullPath).isDirectory();
    }

    @Override
    public long size(String fullPath) {
        if (fullPath == null) {
            return 0L;
        }
        File file = new File(fullPath);
        return file.exists() ? file.length() : 0L;
    }

    @Override
    public boolean delete(String fullPath) {
        if (fullPath == null) {
            return true;
        }
        File file = new File(fullPath);
        if (!file.exists()) {
            return true;
        }
        return file.delete();
    }

    @Override
    public void ensureDir(String dirPath) {
        ensureParent(Paths.get(dirPath));
    }

    @Override
    public List<String> list(String dirPath) {
        File dir = new File(dirPath);
        if (!dir.isDirectory()) {
            return new ArrayList<>();
        }
        String[] names = dir.list();
        if (names == null) {
            return new ArrayList<>();
        }
        List<String> result = new ArrayList<>(names.length);
        for (String name : names) {
            result.add(name);
        }
        return result;
    }

    @Override
    public String resolvePhysicalPath(String filePath, String fileHref) {
        // 与原 FileExistsUtils.resolvePhysicalPath 完全一致：filePath 为存在的绝对路径直接采用
        if (filePath != null && !filePath.isEmpty()) {
            return new File(filePath).exists() ? filePath : null;
        }
        if (fileHref == null || fileHref.isEmpty()) {
            return null;
        }
        String base = basePath();
        // 下载 URL 格式 -> basePath + filemanager/{yearMonth}/{fileName}
        if (fileHref.startsWith(DOWNLOAD_PREFIX)) {
            if (base == null || base.isEmpty()) {
                return null;
            }
            String relative = FileStorageUtils.MODULE_FILEMANAGER + "/"
                    + fileHref.substring(DOWNLOAD_PREFIX.length());
            String joined = join(base, relative);
            return new File(joined).exists() ? joined : null;
        }
        File hrefFile = new File(fileHref);
        if (hrefFile.isAbsolute()) {
            return hrefFile.exists() ? hrefFile.getAbsolutePath() : null;
        }
        if (base != null && !base.isEmpty()) {
            String joined = join(base, fileHref);
            return new File(joined).exists() ? joined : null;
        }
        return hrefFile.exists() ? hrefFile.getAbsolutePath() : null;
    }

    @Override
    public boolean physicalFileExists(String filePath, String fileHref) {
        return resolvePhysicalPath(filePath, fileHref) != null;
    }

    @Override
    public String join(String basePath, String relativePath) {
        String base = basePath.replace('\\', '/');
        String rel = relativePath.replace('\\', '/');
        return base.endsWith("/") ? base + rel : base + "/" + rel;
    }

    /**
     * 20261005-chenweihua：确保父目录存在（复用 FileStorageUtils 的创建语义，失败抛运行时异常）。
     */
    private void ensureParent(Path target) {
        Path parent = target.getParent();
        if (parent == null) {
            return;
        }
        try {
            if (!Files.exists(parent)) {
                Files.createDirectories(parent);
            }
        } catch (IOException e) {
            throw new UncheckedIOException("创建存储目录失败: " + parent, e);
        }
    }
}
