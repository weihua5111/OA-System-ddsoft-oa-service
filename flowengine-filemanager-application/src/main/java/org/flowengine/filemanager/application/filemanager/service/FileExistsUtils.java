package org.flowengine.filemanager.application.filemanager.service;

import org.flowengine.common.core.utils.FileStorageUtils;

import java.io.File;
import java.util.Map;

/**
 * ✅ 20261002-陈伟华：文件物理存在性判定公共工具。
 * 供 FeFileQueryService / FeFileUserRecordService / FileExistsCheckTask /
 * FeFileIntegrityService 等列表查询与扫描任务共用，
 * 统一 filePath/fileHref 到物理文件的解析规则。
 * 意图：所有“物理文件是否存在”的判断只保留这一处实现，
 * 避免各任务/服务各自 new File() 导致字段名或路径解析不一致（曾引发全库误判）。
 */
public final class FileExistsUtils {

    private FileExistsUtils() {
    }

    /**
     * 兼容读取 Map 字段，优先 camelCase（MyBatis SQL 别名），
     * 其次 snake_case，二者均无则返回 null。
     */
    public static String fieldValue(Map<String, Object> file, String camelKey, String snakeKey) {
        Object v = file.get(camelKey);
        if (v == null) {
            v = file.get(snakeKey);
        }
        return v == null ? null : String.valueOf(v);
    }

    /**
     * ✅ 20261002-陈伟华：解析文件物理绝对路径（下载/存在性判定统一收口）。
     * 优先级：filePath 为绝对物理路径时直接采用；为空时按 fileHref 反推：
     * 下载 URL 格式（/fe/file/download/{yearMonth}/{fileName}）按
     * basePath + filemanager/{yearMonth}/{fileName} 映射（与下载控制器一致）；
     * fileHref 为绝对路径直接采用；其余相对路径基于存储根目录拼接。
     * 返回 null 表示无法解析或文件不存在。
     */
    public static String resolvePhysicalPath(String filePath, String fileHref) {
        if (filePath != null && !filePath.isEmpty()) {
            return new File(filePath).exists() ? filePath : null;
        }
        if (fileHref == null || fileHref.isEmpty()) {
            return null;
        }
        String basePath = FileStorageUtils.getBasePath();
        // 下载 URL 格式：/fe/file/download/{yearMonth}/{fileName} ->
        // basePath + filemanager/{yearMonth}/{fileName}（与下载控制器映射一致）
        String DOWNLOAD_PREFIX = "/fe/file/download/";
        if (fileHref.startsWith(DOWNLOAD_PREFIX)) {
            if (basePath == null || basePath.isEmpty()) {
                return null;
            }
            String relative = FileStorageUtils.MODULE_FILEMANAGER + "/"
                + fileHref.substring(DOWNLOAD_PREFIX.length());
            String joined = joinPath(basePath, relative);
            return new File(joined).exists() ? joined : null;
        }
        File hrefFile = new File(fileHref);
        if (hrefFile.isAbsolute()) {
            return hrefFile.exists() ? hrefFile.getAbsolutePath() : null;
        }
        if (basePath != null && !basePath.isEmpty()) {
            String joined = joinPath(basePath, fileHref);
            return new File(joined).exists() ? joined : null;
        }
        return hrefFile.exists() ? hrefFile.getAbsolutePath() : null;
    }

    /**
     * 判断文件物理路径是否存在，解析规则见 resolvePhysicalPath。
     */
    public static boolean physicalFileExists(String filePath, String fileHref) {
        return resolvePhysicalPath(filePath, fileHref) != null;
    }

    /** 拼接存储根目录与相对路径，统一 / 分隔符 */
    static String joinPath(String basePath, String relative) {
        String base = basePath.replace('\\', '/');
        String rel = relative.replace('\\', '/');
        return base.endsWith("/") ? base + rel : base + "/" + rel;
    }
}