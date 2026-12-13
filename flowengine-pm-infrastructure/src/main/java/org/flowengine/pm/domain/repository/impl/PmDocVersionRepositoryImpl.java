package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmDocVersionMapper;
import org.flowengine.infrastructure.pm.persistence.PmDocVersionPO;
import org.flowengine.infrastructure.pm.persistence.converter.PmDocVersionConverter;
import org.flowengine.pm.domain.model.entity.PmDocVersion;
import org.flowengine.pm.domain.repository.PmDocVersionRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_doc_version 仓储实现（：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE。M4 pm P1：Mapper 挂钩 PO，域实体经转换器出入）。 */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmDocVersionRepositoryImpl implements PmDocVersionRepository {

    private final PmDocVersionMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmDocVersion selectById(Long id) {
        LambdaQueryWrapper<PmDocVersionPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmDocVersionPO::getId, id);
        wrapper.eq(PmDocVersionPO::getDelFlag, NOT_DELETED);
        return PmDocVersionConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<PmDocVersion> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmDocVersionPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmDocVersionPO::getId, ids);
        wrapper.eq(PmDocVersionPO::getDelFlag, NOT_DELETED);
        return PmDocVersionConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public List<PmDocVersion> selectByDocumentIdOrderByVersionNo(Long documentId) {
        LambdaQueryWrapper<PmDocVersionPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmDocVersionPO::getDocumentId, documentId);
        wrapper.orderByAsc(PmDocVersionPO::getVersionNo);
        wrapper.eq(PmDocVersionPO::getDelFlag, NOT_DELETED);
        return PmDocVersionConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public List<PmDocVersion> selectByDocumentIds(List<Long> documentIds) {
        LambdaQueryWrapper<PmDocVersionPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmDocVersionPO::getDocumentId, documentIds);
        wrapper.eq(PmDocVersionPO::getDelFlag, NOT_DELETED);
        return PmDocVersionConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public int insert(PmDocVersion entity) {
        PmDocVersionPO po = PmDocVersionConverter.toPO(entity);
        int rows = mapper.insert(po);
        // 雪花 ID 由 MP 在 PO 侧生成，必须回写域实体（调用方 insert 后即读 entity.getId()）
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int updateById(PmDocVersion patch) {
        LambdaUpdateWrapper<PmDocVersionPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmDocVersionPO::getId, patch.getId());
        wrapper.eq(PmDocVersionPO::getDelFlag, NOT_DELETED);
        wrapper
               .set(patch.getDocumentId() != null, PmDocVersionPO::getDocumentId, patch.getDocumentId())
               .set(patch.getVersionNo() != null, PmDocVersionPO::getVersionNo, patch.getVersionNo())
               .set(patch.getOssId() != null, PmDocVersionPO::getOssId, patch.getOssId())
               .set(patch.getFileName() != null, PmDocVersionPO::getFileName, patch.getFileName())
               .set(patch.getFileSize() != null, PmDocVersionPO::getFileSize, patch.getFileSize())
               .set(patch.getUploaderId() != null, PmDocVersionPO::getUploaderId, patch.getUploaderId())
               .set(patch.getUploaderName() != null, PmDocVersionPO::getUploaderName, patch.getUploaderName())
               .set(patch.getRemark() != null, PmDocVersionPO::getRemark, patch.getRemark())
               .set(PmDocVersionPO::getUpdateBy, patch.getUpdateBy())
               .set(PmDocVersionPO::getUpdateTime, patch.getUpdateTime());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmDocVersionPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmDocVersionPO::getId, ids)
               .eq(PmDocVersionPO::getDelFlag, NOT_DELETED)
               .set(PmDocVersionPO::getDelFlag, DELETED)
               .set(PmDocVersionPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}
