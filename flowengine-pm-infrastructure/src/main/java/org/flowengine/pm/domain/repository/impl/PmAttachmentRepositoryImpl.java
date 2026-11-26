package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmAttachmentMapper;
import org.flowengine.pm.domain.model.entity.PmAttachment;
import org.flowengine.pm.domain.repository.PmAttachmentRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_attachment 仓储实现（20261127-chenweihua：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE） */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmAttachmentRepositoryImpl implements PmAttachmentRepository {

    private final PmAttachmentMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmAttachment selectById(Long id) {
        LambdaQueryWrapper<PmAttachment> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmAttachment::getId, id);
        wrapper.eq(PmAttachment::getDelFlag, NOT_DELETED);
        return mapper.selectOne(wrapper);
    }

    @Override
    public List<PmAttachment> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmAttachment> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmAttachment::getId, ids);
        wrapper.eq(PmAttachment::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public List<PmAttachment> selectList(LambdaQueryWrapper<PmAttachment> wrapper) {
        wrapper.eq(PmAttachment::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public IPage<PmAttachment> selectPage(IPage<PmAttachment> page, LambdaQueryWrapper<PmAttachment> wrapper) {
        wrapper.eq(PmAttachment::getDelFlag, NOT_DELETED);
        return mapper.selectPage(page, wrapper);
    }

    @Override
    public long selectCount(LambdaQueryWrapper<PmAttachment> wrapper) {
        wrapper.eq(PmAttachment::getDelFlag, NOT_DELETED);
        return mapper.selectCount(wrapper);
    }

    @Override
    public int insert(PmAttachment entity) {
        return mapper.insert(entity);
    }

    @Override
    public int updateById(PmAttachment patch) {
        LambdaUpdateWrapper<PmAttachment> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmAttachment::getId, patch.getId());
        wrapper.eq(PmAttachment::getDelFlag, NOT_DELETED);
        wrapper
               .set(patch.getProjectId() != null, PmAttachment::getProjectId, patch.getProjectId())
               .set(patch.getTargetType() != null, PmAttachment::getTargetType, patch.getTargetType())
               .set(patch.getTargetId() != null, PmAttachment::getTargetId, patch.getTargetId())
               .set(patch.getOssId() != null, PmAttachment::getOssId, patch.getOssId())
               .set(patch.getFileName() != null, PmAttachment::getFileName, patch.getFileName())
               .set(patch.getFileSize() != null, PmAttachment::getFileSize, patch.getFileSize())
               .set(patch.getUploaderId() != null, PmAttachment::getUploaderId, patch.getUploaderId())
               .set(patch.getUploaderName() != null, PmAttachment::getUploaderName, patch.getUploaderName())
               .set(PmAttachment::getUpdateBy, patch.getUpdateBy())
               .set(PmAttachment::getUpdateTime, patch.getUpdateTime());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmAttachment> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmAttachment::getId, ids)
               .eq(PmAttachment::getDelFlag, NOT_DELETED)
               .set(PmAttachment::getDelFlag, DELETED)
               .set(PmAttachment::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<PmAttachment> selectByProjectId(Long projectId) {
        LambdaQueryWrapper<PmAttachment> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmAttachment::getProjectId, projectId);
        wrapper.eq(PmAttachment::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }
}
