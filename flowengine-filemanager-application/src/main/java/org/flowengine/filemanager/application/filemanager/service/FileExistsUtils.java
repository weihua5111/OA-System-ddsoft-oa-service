package org.flowengine.filemanager.application.filemanager.service;

import org.flowengine.common.core.utils.SpringUtils;
import org.flowengine.filemanager.domain.service.filemanager.FileStorage;

import java.util.Map;

/**
 * ✅ 20261002-陈伟华：文件物理存在性判定公共工具。
 * 供 FeFileQueryService / FeFileUserRecordService / FileExistsCheckTask /
 * FeFileIntegrityService 等列表查询与扫描任务共用，
 * 统一 filePath/fileHref 到物理文件的解析规则。
 * 意图：所有“物理文件是否存在”的判断只保留这一处实现，
 * 避免各任务/服务各自 new File() 导致字段名或路径解析不一致（曾引发全库误判）。
 *
 * <p>20261005-chenweihua：解析规则已收口到存储端口 {@link FileStorage}，本工具仅做静态转调，
 * 不再持有独立实现，避免与 {@code LocalFileStorage.resolvePhysicalPath} 双实现漂移。</p>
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
     *
     * <p>20261005-chenweihua：转发到存储端口，实现唯一。</p>
     */
    public static String resolvePhysicalPath(String filePath, String fileHref) {
        return storage().resolvePhysicalPath(filePath, fileHref);
    }

    /**
     * 判断文件物理路径是否存在，解析规则见 resolvePhysicalPath。
     *
     * <p>20261005-chenweihua：转发到存储端口，实现唯一。</p>
     */
    public static boolean physicalFileExists(String filePath, String fileHref) {
        return storage().physicalFileExists(filePath, fileHref);
    }

    /**
     * 20261005-chenweihua：获取存储端口实现（Spring 单例）。
     */
    private static FileStorage storage() {
        return SpringUtils.getBean(FileStorage.class);
    }
}