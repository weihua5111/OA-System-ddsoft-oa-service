package org.flowengine.partner.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.partner.infrastructure.persistence.FePartnerPortalCoursePO;

/**
 * 20261116-chenweihua
 * 门户课程目录 Mapper（fe_partner_portal_course，迁移 41）。零 XML、零裸 SQL。
 */
@Mapper
public interface FePartnerPortalCourseMapper extends BaseMapper<FePartnerPortalCoursePO> {
}
