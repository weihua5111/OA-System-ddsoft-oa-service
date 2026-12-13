package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmRateMapper;
import org.flowengine.infrastructure.pm.persistence.PmRatePO;
import org.flowengine.infrastructure.pm.persistence.converter.PmRateConverter;
import org.flowengine.pm.domain.model.entity.PmRate;
import org.flowengine.pm.domain.repository.PmRateRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_rate 仓储实现（：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE。M4 pm P1：Mapper 挂钩 PO，域实体经转换器出入）。 */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmRateRepositoryImpl implements PmRateRepository {

    private final PmRateMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmRate selectById(Long id) {
        LambdaQueryWrapper<PmRatePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmRatePO::getId, id);
        wrapper.eq(PmRatePO::getDelFlag, NOT_DELETED);
        return PmRateConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<PmRate> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmRatePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmRatePO::getId, ids);
        wrapper.eq(PmRatePO::getDelFlag, NOT_DELETED);
        return PmRateConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public List<PmRate> selectAllOrderByEffectiveFromDesc() {
        LambdaQueryWrapper<PmRatePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.orderByDesc(PmRatePO::getEffectiveFrom).orderByDesc(PmRatePO::getCreateTime);
        wrapper.eq(PmRatePO::getDelFlag, NOT_DELETED);
        return PmRateConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public List<PmRate> selectAll() {
        LambdaQueryWrapper<PmRatePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmRatePO::getDelFlag, NOT_DELETED);
        return PmRateConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public int insert(PmRate entity) {
        PmRatePO po = PmRateConverter.toPO(entity);
        int rows = mapper.insert(po);
        // 雪花 ID 由 MP 在 PO 侧生成，必须回写域实体（调用方 insert 后即读 entity.getId()）
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int updateById(PmRate patch) {
        LambdaUpdateWrapper<PmRatePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmRatePO::getId, patch.getId());
        wrapper.eq(PmRatePO::getDelFlag, NOT_DELETED);
        wrapper
               .set(patch.getUserId() != null, PmRatePO::getUserId, patch.getUserId())
               .set(patch.getUserName() != null, PmRatePO::getUserName, patch.getUserName())
               .set(patch.getRoleCode() != null, PmRatePO::getRoleCode, patch.getRoleCode())
               .set(patch.getRate() != null, PmRatePO::getRate, patch.getRate())
               .set(patch.getEffectiveFrom() != null, PmRatePO::getEffectiveFrom, patch.getEffectiveFrom())
               .set(PmRatePO::getUpdateBy, patch.getUpdateBy())
               .set(PmRatePO::getUpdateTime, patch.getUpdateTime());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmRatePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmRatePO::getId, ids)
               .eq(PmRatePO::getDelFlag, NOT_DELETED)
               .set(PmRatePO::getDelFlag, DELETED)
               .set(PmRatePO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}
