package org.flowengine.partner.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.partner.infrastructure.persistence.FePartnerIntegrationPO;

/**
 * 20261116-chenweihua
 * 外部集成 Mapper（fe_partner_integration，迁移 51）。零 XML、零裸 SQL。
 */
@Mapper
public interface FePartnerIntegrationMapper extends BaseMapper<FePartnerIntegrationPO> {
}