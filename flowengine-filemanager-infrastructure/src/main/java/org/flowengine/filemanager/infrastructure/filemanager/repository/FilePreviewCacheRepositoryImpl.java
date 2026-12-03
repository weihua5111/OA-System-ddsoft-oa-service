package org.flowengine.filemanager.infrastructure.filemanager.repository;

import lombok.RequiredArgsConstructor;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FilePreviewCache;
import org.flowengine.filemanager.domain.model.filemanager.repository.FilePreviewCacheRepository;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeFilePreviewCacheMapper;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFilePreviewCachePO;
import org.springframework.stereotype.Repository;

/**
 * 预览缓存仓储实现。
 *
 * <p>SQL 与写入字段集合与原 {@code FeFilePreviewService} 直接调用 Mapper 时一致。</p>
 */
@Repository
@RequiredArgsConstructor
public class FilePreviewCacheRepositoryImpl implements FilePreviewCacheRepository {

    private final FeFilePreviewCacheMapper cacheMapper;

    @Override
    public FilePreviewCache findByFileAndHash(String filePath, String fileHash) {
        return toDomain(cacheMapper.selectByFileAndHash(filePath, fileHash));
    }

    @Override
    public void save(FilePreviewCache cache) {
        cacheMapper.insert(toPO(cache));
    }

    @Override
    public int deleteExpired() {
        return cacheMapper.deleteExpired();
    }

    private FilePreviewCache toDomain(FeFilePreviewCachePO po) {
        if (po == null) {
            return null;
        }
        return FilePreviewCache.builder()
                .id(po.getId())
                .fileId(po.getFileId())
                .sourceSuffix(po.getSourceSuffix())
                .cachePath(po.getCachePath())
                .pageRange(po.getPageRange())
                .sourceHash(po.getSourceHash())
                .hitCount(po.getHitCount())
                .createTime(po.getCreateTime())
                .build();
    }

    private FeFilePreviewCachePO toPO(FilePreviewCache model) {
        FeFilePreviewCachePO po = new FeFilePreviewCachePO();
        po.setFileId(model.getFileId());
        po.setSourceSuffix(model.getSourceSuffix());
        po.setCachePath(model.getCachePath());
        po.setPageRange(model.getPageRange());
        po.setSourceHash(model.getSourceHash());
        po.setHitCount(model.getHitCount());
        po.setCreateTime(model.getCreateTime());
        return po;
    }
}
