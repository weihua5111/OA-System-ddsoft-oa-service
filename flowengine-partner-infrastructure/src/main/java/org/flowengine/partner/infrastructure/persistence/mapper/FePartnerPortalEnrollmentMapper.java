package org.flowengine.partner.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.partner.infrastructure.persistence.FePartnerPortalEnrollmentPO;

/**
 * 20261116-chenweihua
 * 课程报名 Mapper（fe_partner_portal_enrollment，迁移 41）。零 XML、零裸 SQL。
 */
@Mapper
public interface FePartnerPortalEnrollmentMapper extends BaseMapper<FePartnerPortalEnrollmentPO> {
}
