package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmDocumentMapper;
import org.flowengine.pm.domain.model.entity.PmDocument;
import org.flowengine.pm.domain.repository.PmDocumentRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_document 仓储实现（20261127-chenweihua：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE） */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmDocumentRepositoryImpl implements PmDocumentRepository {

    private final PmDocumentMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmDocument selectById(Long id) {
        LambdaQueryWrapper<PmDocument> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmDocument::getId, id);
        wrapper.eq(PmDocument::getDelFlag, NOT_DELETED);
        return mapper.selectOne(wrapper);
    }

    @Override
    public List<PmDocument> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmDocument> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmDocument::getId, ids);
        wrapper.eq(PmDocument::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public List<PmDocument> selectList(LambdaQueryWrapper<PmDocument> wrapper) {
        wrapper.eq(PmDocument::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public IPage<PmDocument> selectPage(IPage<PmDocument> page, LambdaQueryWrapper<PmDocument> wrapper) {
        wrapper.eq(PmDocument::getDelFlag, NOT_DELETED);
        return mapper.selectPage(page, wrapper);
    }

    @Override
    public long selectCount(LambdaQueryWrapper<PmDocument> wrapper) {
        wrapper.eq(PmDocument::getDelFlag, NOT_DELETED);
        return mapper.selectCount(wrapper);
    }

    @Override
    public int insert(PmDocument entity) {
        return mapper.insert(entity);
    }

    @Override
    public int updateWithVersion(PmDocument patch, Integer expectedVersion) {
        LambdaUpdateWrapper<PmDocument> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmDocument::getId, patch.getId());
        wrapper.eq(PmDocument::getDelFlag, NOT_DELETED);
        if (expectedVersion != null) {
            wrapper.eq(PmDocument::getVersion, expectedVersion);
        }
        wrapper
               .set(patch.getProjectId() != null, PmDocument::getProjectId, patch.getProjectId())
               .set(patch.getDirId() != null, PmDocument::getDirId, patch.getDirId())
               .set(patch.getName() != null, PmDocument::getName, patch.getName())
               .set(patch.getCurrentVersion() != null, PmDocument::getCurrentVersion, patch.getCurrentVersion())
               .set(patch.getOssId() != null, PmDocument::getOssId, patch.getOssId())
               .set(patch.getFileName() != null, PmDocument::getFileName, patch.getFileName())
               .set(patch.getFileSize() != null, PmDocument::getFileSize, patch.getFileSize())
               .set(patch.getDocType() != null, PmDocument::getDocType, patch.getDocType())
               .set(patch.getTaskId() != null, PmDocument::getTaskId, patch.getTaskId())
               .set(patch.getMilestoneId() != null, PmDocument::getMilestoneId, patch.getMilestoneId())
               .set(patch.getAcceptanceStatus() != null, PmDocument::getAcceptanceStatus, patch.getAcceptanceStatus())
               .set(patch.getAcceptorId() != null, PmDocument::getAcceptorId, patch.getAcceptorId())
               .set(patch.getUploaderId() != null, PmDocument::getUploaderId, patch.getUploaderId())
               .set(patch.getUploaderName() != null, PmDocument::getUploaderName, patch.getUploaderName())
               .set(PmDocument::getUpdateBy, patch.getUpdateBy())
               .set(PmDocument::getUpdateTime, patch.getUpdateTime())
               .setSql("version = version + 1");
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmDocument> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmDocument::getId, ids)
               .eq(PmDocument::getDelFlag, NOT_DELETED)
               .set(PmDocument::getDelFlag, DELETED)
               .set(PmDocument::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<PmDocument> selectByProjectId(Long projectId) {
        LambdaQueryWrapper<PmDocument> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmDocument::getProjectId, projectId);
        wrapper.eq(PmDocument::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }
}
