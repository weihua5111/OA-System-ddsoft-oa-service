package org.flowengine.filemanager.domain.model.filemanager.repository;

import org.flowengine.filemanager.domain.model.filemanager.aggregate.FilePreviewCache;

/**
 * 预览缓存仓储端口（domain）。
 */
public interface FilePreviewCacheRepository {

    /**
     * 按源文件路径 + 内容哈希查询缓存。
     *
     * @return 未命中返回 null（与原 Mapper 语义一致）
     */
    FilePreviewCache findByFileAndHash(String filePath, String fileHash);

    /**
     * 新增缓存记录。
     */
    void save(FilePreviewCache cache);

    /**
     * 删除已过期记录。
     *
     * @return 删除行数
     */
    int deleteExpired();
}
