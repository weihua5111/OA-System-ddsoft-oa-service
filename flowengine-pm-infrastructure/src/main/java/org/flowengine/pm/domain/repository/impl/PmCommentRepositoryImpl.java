package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmCommentMapper;
import org.flowengine.pm.domain.model.entity.PmComment;
import org.flowengine.pm.domain.repository.PmCommentRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_comment 仓储实现（20261127-chenweihua：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE） */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmCommentRepositoryImpl implements PmCommentRepository {

    private final PmCommentMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmComment selectById(Long id) {
        LambdaQueryWrapper<PmComment> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmComment::getId, id);
        wrapper.eq(PmComment::getDelFlag, NOT_DELETED);
        return mapper.selectOne(wrapper);
    }

    @Override
    public List<PmComment> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmComment> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmComment::getId, ids);
        wrapper.eq(PmComment::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public List<PmComment> selectList(LambdaQueryWrapper<PmComment> wrapper) {
        wrapper.eq(PmComment::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public IPage<PmComment> selectPage(IPage<PmComment> page, LambdaQueryWrapper<PmComment> wrapper) {
        wrapper.eq(PmComment::getDelFlag, NOT_DELETED);
        return mapper.selectPage(page, wrapper);
    }

    @Override
    public long selectCount(LambdaQueryWrapper<PmComment> wrapper) {
        wrapper.eq(PmComment::getDelFlag, NOT_DELETED);
        return mapper.selectCount(wrapper);
    }

    @Override
    public int insert(PmComment entity) {
        return mapper.insert(entity);
    }

    @Override
    public int updateById(PmComment patch) {
        LambdaUpdateWrapper<PmComment> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmComment::getId, patch.getId());
        wrapper.eq(PmComment::getDelFlag, NOT_DELETED);
        wrapper
               .set(patch.getProjectId() != null, PmComment::getProjectId, patch.getProjectId())
               .set(patch.getTargetType() != null, PmComment::getTargetType, patch.getTargetType())
               .set(patch.getTargetId() != null, PmComment::getTargetId, patch.getTargetId())
               .set(patch.getContent() != null, PmComment::getContent, patch.getContent())
               .set(patch.getMentions() != null, PmComment::getMentions, patch.getMentions())
               .set(patch.getParentId() != null, PmComment::getParentId, patch.getParentId())
               .set(patch.getCreatorId() != null, PmComment::getCreatorId, patch.getCreatorId())
               .set(patch.getCreatorName() != null, PmComment::getCreatorName, patch.getCreatorName())
               .set(PmComment::getUpdateBy, patch.getUpdateBy())
               .set(PmComment::getUpdateTime, patch.getUpdateTime());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmComment> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmComment::getId, ids)
               .eq(PmComment::getDelFlag, NOT_DELETED)
               .set(PmComment::getDelFlag, DELETED)
               .set(PmComment::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<PmComment> selectByProjectId(Long projectId) {
        LambdaQueryWrapper<PmComment> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmComment::getProjectId, projectId);
        wrapper.eq(PmComment::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }
}
