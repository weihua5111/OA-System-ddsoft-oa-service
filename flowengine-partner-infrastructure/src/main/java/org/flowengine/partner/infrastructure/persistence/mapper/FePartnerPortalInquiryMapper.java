package org.flowengine.partner.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.partner.infrastructure.persistence.FePartnerPortalInquiryPO;

/**
 * 20261116-chenweihua
 * 门户询价 Mapper（fe_partner_portal_inquiry，迁移 43）。零 XML、零裸 SQL。
 */
@Mapper
public interface FePartnerPortalInquiryMapper extends BaseMapper<FePartnerPortalInquiryPO> {
}