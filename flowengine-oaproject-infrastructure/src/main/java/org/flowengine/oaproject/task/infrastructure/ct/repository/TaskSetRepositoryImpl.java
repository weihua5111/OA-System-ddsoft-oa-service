package org.flowengine.oaproject.task.infrastructure.ct.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.ct.model.TaskSet;
import org.flowengine.oaproject.task.domain.ct.repository.TaskSetRepository;
import org.flowengine.oaproject.task.infrastructure.ct.entity.CtSetPO;
import org.flowengine.oaproject.task.infrastructure.ct.mapper.CtSetMapper;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 20261116-chenweihua：任务集仓储实现（ct 重构 T0-07）
 */
@Repository
@RequiredArgsConstructor
public class TaskSetRepositoryImpl implements TaskSetRepository {

    private final CtSetMapper mapper;

    @Override
    public Long save(TaskSet set) {
        CtSetPO po = new CtSetPO();
        BeanUtils.copyProperties(set, po);
        if (set.getId() == null) {
            mapper.insert(po);
            set.setId(po.getId());
        } else {
            po.setUpdateTime(LocalDateTime.now());
            mapper.updateById(po);
        }
        return po.getId();
    }

    @Override
    public TaskSet findById(Long id) {
        return toDomain(mapper.selectById(id));
    }

    @Override
    public List<TaskSet> findAll(int limit) {
        LambdaQueryWrapper<CtSetPO> w = new LambdaQueryWrapper<>();
        w.orderByAsc(CtSetPO::getSortOrder).last("limit " + Math.min(Math.max(limit, 1), 200));
        return mapper.selectList(w).stream().map(this::toDomain).toList();
    }

    private TaskSet toDomain(CtSetPO po) {
        if (po == null) {
            return null;
        }
        TaskSet e = new TaskSet();
        BeanUtils.copyProperties(po, e);
        return e;
    }
}