package org.flowengine.oaproject.task.infrastructure.ct.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.ct.model.TaskMember;
import org.flowengine.oaproject.task.domain.ct.repository.TaskMemberRepository;
import org.flowengine.oaproject.task.infrastructure.ct.entity.CtMemberPO;
import org.flowengine.oaproject.task.infrastructure.ct.mapper.CtMemberMapper;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

/**
 * ct_member 仓储实现（ct 重构 T0-02）
 * 无 del_flag 列，删除为物理删除（关联/流水类数据）。
 */
@Repository
@RequiredArgsConstructor
public class TaskMemberRepositoryImpl implements TaskMemberRepository {

    private final CtMemberMapper mapper;

    @Override
    public Long save(TaskMember entity) {
        CtMemberPO po = new CtMemberPO();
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
    public TaskMember findById(Long id) {
        CtMemberPO po = mapper.selectById(id);
        return toDomain(po);
    }

    @Override
    public List<TaskMember> findByIds(Collection<Long> ids) {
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
    public List<TaskMember> findByTaskId(Long taskId) {
        LambdaQueryWrapper<CtMemberPO> w = new LambdaQueryWrapper<>();
        w.eq(CtMemberPO::getTaskId, taskId);
        return mapper.selectList(w).stream().map(this::toDomain).toList();
    }

    @Override
    public int deleteByTaskId(Long taskId) {
        LambdaQueryWrapper<CtMemberPO> w = new LambdaQueryWrapper<>();
        w.eq(CtMemberPO::getTaskId, taskId);
        return mapper.delete(w);
    }

    @Override
    public List<TaskMember> findByTaskIds(Collection<Long> taskIds) {
        if (taskIds == null || taskIds.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<CtMemberPO> w = new LambdaQueryWrapper<>();
        w.in(CtMemberPO::getTaskId, taskIds);
        return mapper.selectList(w).stream().map(this::toDomain).toList();
    }

    @Override
    public List<Long> findTaskIdsByUser(Long userId, Collection<String> roles) {
        LambdaQueryWrapper<CtMemberPO> w = new LambdaQueryWrapper<>();
        w.eq(CtMemberPO::getUserId, userId);
        if (roles != null && !roles.isEmpty()) {
            w.in(CtMemberPO::getRole, roles);
        }
        w.select(CtMemberPO::getTaskId);
        return mapper.selectList(w).stream().map(CtMemberPO::getTaskId).distinct().toList();
    }

    @Override
    public int removeByTaskIdAndUser(Long taskId, Long userId) {
        LambdaQueryWrapper<CtMemberPO> w = new LambdaQueryWrapper<>();
        w.eq(CtMemberPO::getTaskId, taskId).eq(CtMemberPO::getUserId, userId);
        return mapper.delete(w);
    }

    private TaskMember toDomain(CtMemberPO po) {
        if (po == null) {
            return null;
        }
        TaskMember e = new TaskMember();
        BeanUtils.copyProperties(po, e);
        return e;
    }
}
