package org.flowengine.filemanager.infrastructure.filemanager.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileQuotaRepository;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeFileQuotaMapper;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileQuotaPO;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 20261115-chenweihua：P1-03 文件存储配额仓储适配器。
 */
@Component
@RequiredArgsConstructor
public class FileQuotaRepositoryAdapter implements FileQuotaRepository {

    private final FeFileQuotaMapper quotaMapper;

    @Override
    public Long findQuotaBytes(String subjectType, String subjectId) {
        FeFileQuotaPO po = quotaMapper.selectOne(new LambdaQueryWrapper<FeFileQuotaPO>()
                .eq(FeFileQuotaPO::getSubjectType, subjectType)
                .eq(FeFileQuotaPO::getSubjectId, subjectId)
                .last("LIMIT 1"));
        return po == null ? null : po.getQuotaBytes();
    }

    @Override
    public int upsert(String subjectType, String subjectId, Long quotaBytes, String operator) {
        FeFileQuotaPO existing = quotaMapper.selectOne(new LambdaQueryWrapper<FeFileQuotaPO>()
                .eq(FeFileQuotaPO::getSubjectType, subjectType)
                .eq(FeFileQuotaPO::getSubjectId, subjectId)
                .last("LIMIT 1"));
        LocalDateTime now = LocalDateTime.now();
        if (existing == null) {
            FeFileQuotaPO po = new FeFileQuotaPO();
            po.setSubjectType(subjectType);
            po.setSubjectId(subjectId);
            po.setQuotaBytes(quotaBytes);
            po.setCreateBy(operator);
            po.setCreateTime(now);
            po.setUpdateBy(operator);
            po.setUpdateTime(now);
            return quotaMapper.insert(po);
        }
        existing.setQuotaBytes(quotaBytes);
        existing.setUpdateBy(operator);
        existing.setUpdateTime(now);
        return quotaMapper.updateById(existing);
    }
}