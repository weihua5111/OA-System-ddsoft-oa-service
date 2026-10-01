package org.flowengine.filemanager.application.filemanager.service;

import org.flowengine.common.core.utils.FileStorageUtils;

import java.io.File;
import java.util.Map;

/**
 * ✅ 20261001-陈伟华：文件物理存在性判定公共工具。
 * 供 FeFileQueryService / FeFileUserRecordService 等列表查询共用，
 * 统一 filePath/fileHref 到物理文件的解析规则。
 */
final class FileExistsUtils {

    private FileExistsUtils() {
    }

    /**
     * 兼容读取 Map 字段，优先 camelCase（MyBatis SQL 别名），
     * 其次 snake_case，二者均无则返回 null。
     */
    static String fieldValue(Map<String, Object> file, String camelKey, String snakeKey) {
        Object v = file.get(camelKey);
        if (v == null) {
            v = file.get(snakeKey);
        }
        return v == null ? null : String.valueOf(v);
    }

    /**
     * 判断文件物理路径是否存在。
     * filePath 为绝对物理路径时直接检测；filePath 为空时按 fileHref 反推：
     * 下载 URL 格式（/fe/file/download/{yearMonth}/{fileName}）按
     * basePath + filemanager/{yearMonth}/{fileName} 映射（与下载控制器一致）；
     * 绝对路径直接检测；其余相对路径基于存储根目录拼接检测。
     */
    static boolean physicalFileExists(String filePath, String fileHref) {
        if (filePath != null && !filePath.isEmpty()) {
            return new File(filePath).exists();
        }
        if (fileHref == null || fileHref.isEmpty()) {
            return false;
        }
        String basePath = FileStorageUtils.getBasePath();
        // 下载 URL 格式：/fe/file/download/{yearMonth}/{fileName} ->
        // basePath + filemanager/{yearMonth}/{fileName}（与下载控制器映射一致）
        String DOWNLOAD_PREFIX = "/fe/file/download/";
        if (fileHref.startsWith(DOWNLOAD_PREFIX)) {
            if (basePath == null || basePath.isEmpty()) {
                return false;
            }
            String relative = FileStorageUtils.MODULE_FILEMANAGER + "/"
                + fileHref.substring(DOWNLOAD_PREFIX.length());
            return new File(joinPath(basePath, relative)).exists();
        }
        File hrefFile = new File(fileHref);
        if (hrefFile.isAbsolute()) {
            return hrefFile.exists();
        }
        if (basePath != null && !basePath.isEmpty()) {
            return new File(joinPath(basePath, fileHref)).exists();
        }
        return hrefFile.exists();
    }

    /** 拼接存储根目录与相对路径，统一 / 分隔符 */
    static String joinPath(String basePath, String relative) {
        String base = basePath.replace('\\', '/');
        String rel = relative.replace('\\', '/');
        return base.endsWith("/") ? base + rel : base + "/" + rel;
    }
}