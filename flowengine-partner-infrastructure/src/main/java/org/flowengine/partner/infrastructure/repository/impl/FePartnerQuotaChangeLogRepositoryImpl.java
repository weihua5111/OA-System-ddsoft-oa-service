package org.flowengine.partner.infrastructure.repository.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.partner.domain.entity.FePartnerQuotaChangeLog;
import org.flowengine.partner.domain.repository.FePartnerQuotaChangeLogRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerQuotaChangeLogPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerQuotaChangeLogConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerQuotaChangeLogMapper;
import org.springframework.stereotype.Repository;

/**
 * 配额变更日志仓储实现（零 XML、零裸 SQL）。
 * 20261116-chenweihua：只追加留痕，无查询/更新/删除端点。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerQuotaChangeLogRepositoryImpl implements FePartnerQuotaChangeLogRepository {

    private final FePartnerQuotaChangeLogMapper mapper;

    @Override
    public Long insert(FePartnerQuotaChangeLog entity) {
        FePartnerQuotaChangeLogPO po = FePartnerQuotaChangeLogConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }
}
