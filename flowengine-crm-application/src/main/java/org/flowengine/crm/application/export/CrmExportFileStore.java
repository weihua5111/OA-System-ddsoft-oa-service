package org.flowengine.crm.application.export;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.FileStorageUtils;
import org.flowengine.common.core.utils.SecurityPathUtils;
import org.flowengine.common.core.utils.StringUtils;
import org.springframework.stereotype.Component;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * 导出文件落盘。
 *
 * <p>20261026-chenweihua：落在项目既有的文件存储根目录下（{@link FileStorageUtils#getBasePath()}），
 * 不硬编码路径 —— 根目录是按操作系统 / 环境变量定的，写死路径换个环境就 404。
 *
 * <p>子目录固定为 {@code crm/export}（不带年月）：导出文件名里已经带时间戳，
 * 再按年月分目录会让「三个月前导出的文件」在下载时找不到月目录。
 */
@Component("crmExportFileStore")
public class CrmExportFileStore {

    /** 存储根目录下的 CRM 导出子目录 */
    private static final String[] EXPORT_SUB_DIR = {"crm", "export"};

    /** 导出目录（不存在则创建） */
    public Path exportDir() {
        String basePath = FileStorageUtils.getBasePath();
        if (StringUtils.isBlank(basePath)) {
            throw new ServiceException("文件存储根路径未配置，无法落导出文件");
        }
        Path dir = Paths.get(basePath, EXPORT_SUB_DIR);
        try {
            Files.createDirectories(dir);
        } catch (IOException e) {
            throw new ServiceException("创建导出目录失败：" + dir);
        }
        return dir;
    }

    /**
     * 解析导出文件路径。
     *
     * <p>文件名来自库里（服务端生成），仍要收在导出目录内 ——
     * 万一哪天的数据被改坏，也不能让下载接口读到导出目录之外的文件。
     */
    public Path resolve(String fileName) {
        Path dir = exportDir();
        return Paths.get(SecurityPathUtils.resolveWithinRoot(dir.toString(), fileName));
    }

    /** 打开 UTF-8 写入器 */
    public BufferedWriter openWriter(Path path) throws IOException {
        return Files.newBufferedWriter(path, StandardCharsets.UTF_8);
    }
}
