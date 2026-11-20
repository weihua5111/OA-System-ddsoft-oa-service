package org.flowengine.oaproject.task.infrastructure.ct.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.ct.model.TaskComment;
import org.flowengine.oaproject.task.domain.ct.repository.TaskCommentRepository;
import org.flowengine.oaproject.task.infrastructure.ct.entity.CtCommentPO;
import org.flowengine.oaproject.task.infrastructure.ct.mapper.CtCommentMapper;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

/**
 * ct_comment 仓储实现（ct 重构 T0-02）
 * 逻辑删除由 PO @TableLogic 承载，查询自动过滤。
 */
@Repository
@RequiredArgsConstructor
public class TaskCommentRepositoryImpl implements TaskCommentRepository {

    private final CtCommentMapper mapper;

    @Override
    public Long save(TaskComment entity) {
        CtCommentPO po = new CtCommentPO();
        BeanUtils.copyProperties(entity, po);
        if (entity.getId() == null) {
            mapper.insert(po);
            entity.setId(po.getId());
        } else {
            po.setUpdateTime(java.time.LocalDateTime.now());
            mapper.updateById(po);
        }
        return po.getId();
    }

    @Override
    public TaskComment findById(Long id) {
        CtCommentPO po = mapper.selectById(id);
        return toDomain(po);
    }

    @Override
    public List<TaskComment> findByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return mapper.selectByIds(ids).stream().map(this::toDomain).toList();
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        return mapper.deleteByIds(ids);
    }

    @Override
    public List<TaskComment> findByTaskId(Long taskId) {
        LambdaQueryWrapper<CtCommentPO> w = new LambdaQueryWrapper<>();
        w.eq(CtCommentPO::getTaskId, taskId);
        return mapper.selectList(w).stream().map(this::toDomain).toList();
    }

    @Override
    public int deleteByTaskId(Long taskId) {
        LambdaQueryWrapper<CtCommentPO> w = new LambdaQueryWrapper<>();
        w.eq(CtCommentPO::getTaskId, taskId);
        return mapper.delete(w);
    }

    @Override
    public int incrementLike(Long id) {
        CtCommentPO po = mapper.selectById(id);
        if (po == null) {
            return 0;
        }
        po.setLikeCount((po.getLikeCount() == null ? 0 : po.getLikeCount()) + 1);
        return mapper.updateById(po);
    }

    private TaskComment toDomain(CtCommentPO po) {
        if (po == null) {
            return null;
        }
        TaskComment e = new TaskComment();
        BeanUtils.copyProperties(po, e);
        return e;
    }
}
