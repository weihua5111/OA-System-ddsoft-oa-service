package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.crm.domain.entity.FeCrmBlessingConfig;
import org.flowengine.crm.domain.repository.FeCrmBlessingConfigRepository;
import org.flowengine.crm.infrastructure.mapper.FeCrmBlessingConfigMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmBlessingConfigPO;
import org.flowengine.crm.infrastructure.persistence.converter.FeCrmBlessingConfigConverter;
import org.springframework.stereotype.Repository;

/**
 * 20261102-chenweihua
 * 自动祝福配置仓储实现（BP-07）。
 *
 * <p>零 XML、零裸 SQL：全部条件用 LambdaQueryWrapper 拼装，字段名由方法引用推导。
 */
@RequiredArgsConstructor
@Repository
public class FeCrmBlessingConfigRepositoryImpl implements FeCrmBlessingConfigRepository {

    private final FeCrmBlessingConfigMapper mapper;

    /** 逻辑删除标记：0 有效 / 1 已删除 */
    private static final String NOT_DELETED = "0";

    @Override
    public FeCrmBlessingConfig selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeCrmBlessingConfigPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmBlessingConfigPO::getId, id)
                .eq(FeCrmBlessingConfigPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeCrmBlessingConfigConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public FeCrmBlessingConfig selectByKind(String configKind) {
        if (configKind == null) {
            return null;
        }
        LambdaQueryWrapper<FeCrmBlessingConfigPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmBlessingConfigPO::getConfigKind, configKind)
                .eq(FeCrmBlessingConfigPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeCrmBlessingConfigConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public Long insert(FeCrmBlessingConfig entity) {
        FeCrmBlessingConfigPO po = FeCrmBlessingConfigConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FeCrmBlessingConfig entity) {
        return mapper.updateById(FeCrmBlessingConfigConverter.toPO(entity));
    }
}
