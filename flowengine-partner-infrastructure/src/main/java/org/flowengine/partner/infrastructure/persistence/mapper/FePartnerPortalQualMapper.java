package org.flowengine.partner.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.partner.infrastructure.persistence.FePartnerPortalQualPO;

/**
 * 20261116-chenweihua
 * 门户资质 Mapper（fe_partner_portal_qual，迁移 46）。零 XML、零裸 SQL。
 */
@Mapper
public interface FePartnerPortalQualMapper extends BaseMapper<FePartnerPortalQualPO> {
}