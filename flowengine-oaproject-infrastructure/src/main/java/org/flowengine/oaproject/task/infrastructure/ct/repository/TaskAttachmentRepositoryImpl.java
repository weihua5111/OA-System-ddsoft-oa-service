package org.flowengine.oaproject.task.infrastructure.ct.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.ct.model.TaskAttachment;
import org.flowengine.oaproject.task.domain.ct.repository.TaskAttachmentRepository;
import org.flowengine.oaproject.task.infrastructure.ct.entity.CtAttachmentPO;
import org.flowengine.oaproject.task.infrastructure.ct.mapper.CtAttachmentMapper;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

/**
 * ct_attachment 仓储实现（ct 重构 T0-02）
 * 逻辑删除由 PO @TableLogic 承载，查询自动过滤。
 */
@Repository
@RequiredArgsConstructor
public class TaskAttachmentRepositoryImpl implements TaskAttachmentRepository {

    private final CtAttachmentMapper mapper;

    @Override
    public Long save(TaskAttachment entity) {
        CtAttachmentPO po = new CtAttachmentPO();
        BeanUtils.copyProperties(entity, po);
        if (entity.getId() == null) {
            mapper.insert(po);
            entity.setId(po.getId());
        } else {
            mapper.updateById(po);
        }
        return po.getId();
    }

    @Override
    public TaskAttachment findById(Long id) {
        CtAttachmentPO po = mapper.selectById(id);
        return toDomain(po);
    }

    @Override
    public List<TaskAttachment> findByIds(Collection<Long> ids) {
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
    public List<TaskAttachment> findByBiz(String bizType, Long bizId) {
        LambdaQueryWrapper<CtAttachmentPO> w = new LambdaQueryWrapper<>();
        w.eq(CtAttachmentPO::getBizType, bizType).eq(CtAttachmentPO::getBizId, bizId);
        return mapper.selectList(w).stream().map(this::toDomain).toList();
    }

    private TaskAttachment toDomain(CtAttachmentPO po) {
        if (po == null) {
            return null;
        }
        TaskAttachment e = new TaskAttachment();
        BeanUtils.copyProperties(po, e);
        return e;
    }
}
