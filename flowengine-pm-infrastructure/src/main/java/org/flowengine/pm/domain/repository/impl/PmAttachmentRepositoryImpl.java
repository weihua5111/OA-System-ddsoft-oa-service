package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmAttachmentMapper;
import org.flowengine.infrastructure.pm.persistence.PmAttachmentPO;
import org.flowengine.infrastructure.pm.persistence.converter.PmAttachmentConverter;
import org.flowengine.pm.domain.model.entity.PmAttachment;
import org.flowengine.pm.domain.repository.PmAttachmentRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_attachment 仓储实现（：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE。M4 pm P2：Mapper 挂钩 PO，域实体经转换器出入）。 */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmAttachmentRepositoryImpl implements PmAttachmentRepository {

    private final PmAttachmentMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmAttachment selectById(Long id) {
        LambdaQueryWrapper<PmAttachmentPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmAttachmentPO::getId, id);
        wrapper.eq(PmAttachmentPO::getDelFlag, NOT_DELETED);
        return PmAttachmentConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<PmAttachment> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmAttachmentPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmAttachmentPO::getId, ids);
        wrapper.eq(PmAttachmentPO::getDelFlag, NOT_DELETED);
        return PmAttachmentConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public List<PmAttachment> selectByTarget(String targetType, Long targetId) {
        LambdaQueryWrapper<PmAttachmentPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmAttachmentPO::getTargetType, targetType);
        wrapper.eq(PmAttachmentPO::getTargetId, targetId);
        wrapper.orderByDesc(PmAttachmentPO::getCreateTime);
        wrapper.eq(PmAttachmentPO::getDelFlag, NOT_DELETED);
        return PmAttachmentConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public List<PmAttachment> selectByProjectIdAndTargetTypeAndTargetIds(Long projectId, String targetType, List<Long> targetIds) {
        if (targetIds == null || targetIds.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmAttachmentPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmAttachmentPO::getProjectId, projectId)
               .eq(PmAttachmentPO::getTargetType, targetType)
               .in(PmAttachmentPO::getTargetId, targetIds);
        wrapper.eq(PmAttachmentPO::getDelFlag, NOT_DELETED);
        return PmAttachmentConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public int insert(PmAttachment entity) {
        PmAttachmentPO po = PmAttachmentConverter.toPO(entity);
        int rows = mapper.insert(po);
        // 雪花 ID 由 MP 在 PO 侧生成，必须回写域实体（调用方 insert 后即读 entity.getId()）
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int updateById(PmAttachment patch) {
        LambdaUpdateWrapper<PmAttachmentPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmAttachmentPO::getId, patch.getId());
        wrapper.eq(PmAttachmentPO::getDelFlag, NOT_DELETED);
        wrapper
               .set(patch.getProjectId() != null, PmAttachmentPO::getProjectId, patch.getProjectId())
               .set(patch.getTargetType() != null, PmAttachmentPO::getTargetType, patch.getTargetType())
               .set(patch.getTargetId() != null, PmAttachmentPO::getTargetId, patch.getTargetId())
               .set(patch.getOssId() != null, PmAttachmentPO::getOssId, patch.getOssId())
               .set(patch.getFileName() != null, PmAttachmentPO::getFileName, patch.getFileName())
               .set(patch.getFileSize() != null, PmAttachmentPO::getFileSize, patch.getFileSize())
               .set(patch.getUploaderId() != null, PmAttachmentPO::getUploaderId, patch.getUploaderId())
               .set(patch.getUploaderName() != null, PmAttachmentPO::getUploaderName, patch.getUploaderName())
               .set(PmAttachmentPO::getUpdateBy, patch.getUpdateBy())
               .set(PmAttachmentPO::getUpdateTime, patch.getUpdateTime());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmAttachmentPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmAttachmentPO::getId, ids)
               .eq(PmAttachmentPO::getDelFlag, NOT_DELETED)
               .set(PmAttachmentPO::getDelFlag, DELETED)
               .set(PmAttachmentPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<PmAttachment> selectByProjectId(Long projectId) {
        LambdaQueryWrapper<PmAttachmentPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmAttachmentPO::getProjectId, projectId);
        wrapper.eq(PmAttachmentPO::getDelFlag, NOT_DELETED);
        return PmAttachmentConverter.toDomainList(mapper.selectList(wrapper));
    }
}
