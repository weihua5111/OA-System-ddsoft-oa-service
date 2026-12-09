package org.flowengine.partner.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.partner.infrastructure.persistence.FePartnerPortalAfterSalesPO;

/**
 * 门户售后 Mapper（fe_partner_portal_after_sales，迁移 V20261209_01）。零 XML、零裸 SQL。
 */
@Mapper
public interface FePartnerPortalAfterSalesMapper extends BaseMapper<FePartnerPortalAfterSalesPO> {
}
