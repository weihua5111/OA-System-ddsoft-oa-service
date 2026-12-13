package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmCommentMapper;
import org.flowengine.infrastructure.pm.persistence.PmCommentPO;
import org.flowengine.infrastructure.pm.persistence.converter.PmCommentConverter;
import org.flowengine.pm.domain.model.entity.PmComment;
import org.flowengine.pm.domain.repository.PmCommentRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_comment 仓储实现（：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE。M4 pm P2：Mapper 挂钩 PO，域实体经转换器出入）。 */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmCommentRepositoryImpl implements PmCommentRepository {

    private final PmCommentMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmComment selectById(Long id) {
        LambdaQueryWrapper<PmCommentPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmCommentPO::getId, id);
        wrapper.eq(PmCommentPO::getDelFlag, NOT_DELETED);
        return PmCommentConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<PmComment> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmCommentPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmCommentPO::getId, ids);
        wrapper.eq(PmCommentPO::getDelFlag, NOT_DELETED);
        return PmCommentConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public List<PmComment> selectByTarget(String targetType, Long targetId) {
        LambdaQueryWrapper<PmCommentPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmCommentPO::getTargetType, targetType);
        wrapper.eq(PmCommentPO::getTargetId, targetId);
        wrapper.orderByAsc(PmCommentPO::getCreateTime).orderByAsc(PmCommentPO::getId);
        wrapper.eq(PmCommentPO::getDelFlag, NOT_DELETED);
        return PmCommentConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public List<PmComment> selectByProjectIdAndTargetTypeAndTargetIds(Long projectId, String targetType, List<Long> targetIds) {
        if (targetIds == null || targetIds.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmCommentPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmCommentPO::getProjectId, projectId)
               .eq(PmCommentPO::getTargetType, targetType)
               .in(PmCommentPO::getTargetId, targetIds);
        wrapper.eq(PmCommentPO::getDelFlag, NOT_DELETED);
        return PmCommentConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public int insert(PmComment entity) {
        PmCommentPO po = PmCommentConverter.toPO(entity);
        int rows = mapper.insert(po);
        // 雪花 ID 由 MP 在 PO 侧生成，必须回写域实体（调用方 insert 后即读 entity.getId()）
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int updateById(PmComment patch) {
        LambdaUpdateWrapper<PmCommentPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmCommentPO::getId, patch.getId());
        wrapper.eq(PmCommentPO::getDelFlag, NOT_DELETED);
        wrapper
               .set(patch.getProjectId() != null, PmCommentPO::getProjectId, patch.getProjectId())
               .set(patch.getTargetType() != null, PmCommentPO::getTargetType, patch.getTargetType())
               .set(patch.getTargetId() != null, PmCommentPO::getTargetId, patch.getTargetId())
               .set(patch.getContent() != null, PmCommentPO::getContent, patch.getContent())
               .set(patch.getMentions() != null, PmCommentPO::getMentions, patch.getMentions())
               .set(patch.getParentId() != null, PmCommentPO::getParentId, patch.getParentId())
               .set(patch.getCreatorId() != null, PmCommentPO::getCreatorId, patch.getCreatorId())
               .set(patch.getCreatorName() != null, PmCommentPO::getCreatorName, patch.getCreatorName())
               .set(PmCommentPO::getUpdateBy, patch.getUpdateBy())
               .set(PmCommentPO::getUpdateTime, patch.getUpdateTime());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmCommentPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmCommentPO::getId, ids)
               .eq(PmCommentPO::getDelFlag, NOT_DELETED)
               .set(PmCommentPO::getDelFlag, DELETED)
               .set(PmCommentPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<PmComment> selectByProjectId(Long projectId) {
        LambdaQueryWrapper<PmCommentPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmCommentPO::getProjectId, projectId);
        wrapper.eq(PmCommentPO::getDelFlag, NOT_DELETED);
        return PmCommentConverter.toDomainList(mapper.selectList(wrapper));
    }
}
