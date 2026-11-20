package org.flowengine.oaproject.task.infrastructure.ct.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.ct.model.Acceptance;
import org.flowengine.oaproject.task.domain.ct.repository.AcceptanceRepository;
import org.flowengine.oaproject.task.infrastructure.ct.entity.CtAcceptancePO;
import org.flowengine.oaproject.task.infrastructure.ct.mapper.CtAcceptanceMapper;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 20261116-chenweihua：验收仓储实现（ct 重构 T0-04）
 */
@Repository
@RequiredArgsConstructor
public class AcceptanceRepositoryImpl implements AcceptanceRepository {

    private final CtAcceptanceMapper mapper;

    @Override
    public Long save(Acceptance entity) {
        CtAcceptancePO po = new CtAcceptancePO();
        BeanUtils.copyProperties(entity, po);
        if (entity.getId() == null) {
            mapper.insert(po);
            entity.setId(po.getId());
        } else {
            po.setUpdateTime(LocalDateTime.now());
            mapper.updateById(po);
        }
        return po.getId();
    }

    @Override
    public Acceptance findById(Long id) {
        return toDomain(mapper.selectById(id));
    }

    @Override
    public List<Acceptance> findByTaskId(Long taskId) {
        LambdaQueryWrapper<CtAcceptancePO> w = new LambdaQueryWrapper<>();
        w.eq(CtAcceptancePO::getTaskId, taskId).orderByDesc(CtAcceptancePO::getCreateTime);
        return mapper.selectList(w).stream().map(this::toDomain).toList();
    }

    @Override
    public boolean existsPassed(Long taskId) {
        LambdaQueryWrapper<CtAcceptancePO> w = new LambdaQueryWrapper<>();
        w.eq(CtAcceptancePO::getTaskId, taskId).eq(CtAcceptancePO::getResult, 1);
        return mapper.selectCount(w) > 0;
    }

    private Acceptance toDomain(CtAcceptancePO po) {
        if (po == null) {
            return null;
        }
        Acceptance e = new Acceptance();
        BeanUtils.copyProperties(po, e);
        return e;
    }
}