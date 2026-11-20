package org.flowengine.oaproject.task.infrastructure.ct.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.ct.model.Risk;
import org.flowengine.oaproject.task.domain.ct.repository.RiskRepository;
import org.flowengine.oaproject.task.infrastructure.ct.entity.CtRiskPO;
import org.flowengine.oaproject.task.infrastructure.ct.mapper.CtRiskMapper;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 20261116-chenweihua：风险仓储实现（ct 重构 T0-07）
 */
@Repository
@RequiredArgsConstructor
public class RiskRepositoryImpl implements RiskRepository {

    private final CtRiskMapper mapper;

    @Override
    public Long save(Risk risk) {
        CtRiskPO po = new CtRiskPO();
        BeanUtils.copyProperties(risk, po);
        if (risk.getId() == null) {
            mapper.insert(po);
            risk.setId(po.getId());
        } else {
            po.setUpdateTime(LocalDateTime.now());
            mapper.updateById(po);
        }
        return po.getId();
    }

    @Override
    public Risk findOpenByTaskAndType(Long taskId, String riskType) {
        LambdaQueryWrapper<CtRiskPO> w = new LambdaQueryWrapper<>();
        w.eq(CtRiskPO::getTaskId, taskId).eq(CtRiskPO::getRiskType, riskType)
                .eq(CtRiskPO::getStatus, 0);
        CtRiskPO po = mapper.selectOne(w);
        return toDomain(po);
    }

    @Override
    public List<Risk> findOpen(int limit) {
        LambdaQueryWrapper<CtRiskPO> w = new LambdaQueryWrapper<>();
        w.eq(CtRiskPO::getStatus, 0).orderByDesc(CtRiskPO::getRiskLevel)
                .last("limit " + Math.min(Math.max(limit, 1), 200));
        return mapper.selectList(w).stream().map(this::toDomain).toList();
    }

    private Risk toDomain(CtRiskPO po) {
        if (po == null) {
            return null;
        }
        Risk e = new Risk();
        BeanUtils.copyProperties(po, e);
        return e;
    }
}