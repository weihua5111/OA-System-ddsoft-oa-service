package org.flowengine.partner.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.partner.infrastructure.persistence.FePartnerPortalOrderPO;

/**
 * 20261116-chenweihua
 * 伙伴订单 Mapper（fe_partner_portal_order，迁移 43）。零 XML、零裸 SQL。
 */
@Mapper
public interface FePartnerPortalOrderMapper extends BaseMapper<FePartnerPortalOrderPO> {
}