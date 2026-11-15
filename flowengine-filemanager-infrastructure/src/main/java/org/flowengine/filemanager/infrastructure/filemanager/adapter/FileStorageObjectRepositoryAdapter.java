package org.flowengine.filemanager.infrastructure.filemanager.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileStorageObjectRepository;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeFileStorageObjectMapper;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileStorageObjectPO;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 20261115-chenweihua：P1-08 内容寻址存储对象仓储适配器。
 */
@Component
@RequiredArgsConstructor
public class FileStorageObjectRepositoryAdapter implements FileStorageObjectRepository {

    private final FeFileStorageObjectMapper objectMapper;

    @Override
    public String findPathByHash(String contentHash) {
        FeFileStorageObjectPO po = objectMapper.selectOne(new LambdaQueryWrapper<FeFileStorageObjectPO>()
                .eq(FeFileStorageObjectPO::getContentHash, contentHash)
                .last("LIMIT 1"));
        return po == null ? null : po.getPhysicalPath();
    }

    @Override
    public Long findIdByPath(String physicalPath) {
        FeFileStorageObjectPO po = objectMapper.selectOne(new LambdaQueryWrapper<FeFileStorageObjectPO>()
                .eq(FeFileStorageObjectPO::getPhysicalPath, physicalPath)
                .last("LIMIT 1"));
        return po == null ? null : po.getId();
    }

    @Override
    public long register(String contentHash, String physicalPath, long sizeBytes, String suffix) {
        FeFileStorageObjectPO po = new FeFileStorageObjectPO();
        po.setContentHash(contentHash);
        po.setPhysicalPath(physicalPath);
        po.setRefCount(1L);
        po.setSizeBytes(sizeBytes);
        po.setSuffix(suffix);
        po.setCreateTime(LocalDateTime.now());
        po.setUpdateTime(LocalDateTime.now());
        objectMapper.insert(po);
        return po.getId();
    }

    @Override
    public void incrementRef(Long id) {
        objectMapper.incrementRef(id);
    }

    @Override
    public long decrementRef(Long id) {
        objectMapper.decrementRef(id);
        FeFileStorageObjectPO po = objectMapper.selectById(id);
        return po == null || po.getRefCount() == null ? 0L : po.getRefCount();
    }

    @Override
    public void deleteObject(Long id) {
        objectMapper.deleteById(id);
    }
}