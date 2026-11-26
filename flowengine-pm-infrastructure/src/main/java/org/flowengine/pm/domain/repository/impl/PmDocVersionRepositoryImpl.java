package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmDocVersionMapper;
import org.flowengine.pm.domain.model.entity.PmDocVersion;
import org.flowengine.pm.domain.repository.PmDocVersionRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_doc_version 仓储实现（20261127-chenweihua：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE） */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmDocVersionRepositoryImpl implements PmDocVersionRepository {

    private final PmDocVersionMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmDocVersion selectById(Long id) {
        LambdaQueryWrapper<PmDocVersion> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmDocVersion::getId, id);
        wrapper.eq(PmDocVersion::getDelFlag, NOT_DELETED);
        return mapper.selectOne(wrapper);
    }

    @Override
    public List<PmDocVersion> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmDocVersion> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmDocVersion::getId, ids);
        wrapper.eq(PmDocVersion::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public List<PmDocVersion> selectList(LambdaQueryWrapper<PmDocVersion> wrapper) {
        wrapper.eq(PmDocVersion::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public IPage<PmDocVersion> selectPage(IPage<PmDocVersion> page, LambdaQueryWrapper<PmDocVersion> wrapper) {
        wrapper.eq(PmDocVersion::getDelFlag, NOT_DELETED);
        return mapper.selectPage(page, wrapper);
    }

    @Override
    public long selectCount(LambdaQueryWrapper<PmDocVersion> wrapper) {
        wrapper.eq(PmDocVersion::getDelFlag, NOT_DELETED);
        return mapper.selectCount(wrapper);
    }

    @Override
    public int insert(PmDocVersion entity) {
        return mapper.insert(entity);
    }

    @Override
    public int updateById(PmDocVersion patch) {
        LambdaUpdateWrapper<PmDocVersion> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmDocVersion::getId, patch.getId());
        wrapper.eq(PmDocVersion::getDelFlag, NOT_DELETED);
        wrapper
               .set(patch.getDocumentId() != null, PmDocVersion::getDocumentId, patch.getDocumentId())
               .set(patch.getVersionNo() != null, PmDocVersion::getVersionNo, patch.getVersionNo())
               .set(patch.getOssId() != null, PmDocVersion::getOssId, patch.getOssId())
               .set(patch.getFileName() != null, PmDocVersion::getFileName, patch.getFileName())
               .set(patch.getFileSize() != null, PmDocVersion::getFileSize, patch.getFileSize())
               .set(patch.getUploaderId() != null, PmDocVersion::getUploaderId, patch.getUploaderId())
               .set(patch.getUploaderName() != null, PmDocVersion::getUploaderName, patch.getUploaderName())
               .set(patch.getRemark() != null, PmDocVersion::getRemark, patch.getRemark())
               .set(PmDocVersion::getUpdateBy, patch.getUpdateBy())
               .set(PmDocVersion::getUpdateTime, patch.getUpdateTime());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmDocVersion> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmDocVersion::getId, ids)
               .eq(PmDocVersion::getDelFlag, NOT_DELETED)
               .set(PmDocVersion::getDelFlag, DELETED)
               .set(PmDocVersion::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}
