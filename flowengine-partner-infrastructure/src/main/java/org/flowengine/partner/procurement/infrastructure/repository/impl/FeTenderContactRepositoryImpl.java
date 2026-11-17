package org.flowengine.partner.procurement.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.partner.procurement.domain.entity.FeTenderContact;
import org.flowengine.partner.procurement.domain.repository.FeTenderContactRepository;
import org.flowengine.partner.procurement.infrastructure.persistence.FeTenderContactPO;
import org.flowengine.partner.procurement.infrastructure.persistence.converter.FeTenderContactConverter;
import org.flowengine.partner.procurement.infrastructure.persistence.mapper.FeTenderContactMapper;
import org.springframework.stereotype.Repository;

/**
 * 门户联系信息仓储实现（06 卷）。20261117-chenweihua：单行配置，selectFirst 取首行（selectList+findFirst，免 .last）；零裸 SQL。
 */
@RequiredArgsConstructor
@Repository
public class FeTenderContactRepositoryImpl implements FeTenderContactRepository {

    private final FeTenderContactMapper mapper;

    private static final String NOT_DELETED = "0";

    @Override
    public FeTenderContact selectFirst() {
        LambdaQueryWrapper<FeTenderContactPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderContactPO::getDelFlag, NOT_DELETED).orderByAsc(FeTenderContactPO::getId);
        return mapper.selectList(wrapper).stream().findFirst()
                .map(FeTenderContactConverter::toDomain).orElse(null);
    }

    @Override
    public int insert(FeTenderContact entity) {
        FeTenderContactPO po = FeTenderContactConverter.toPO(entity);
        int rows = mapper.insert(po);
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int update(FeTenderContact entity) {
        return mapper.updateById(FeTenderContactConverter.toPO(entity));
    }
}