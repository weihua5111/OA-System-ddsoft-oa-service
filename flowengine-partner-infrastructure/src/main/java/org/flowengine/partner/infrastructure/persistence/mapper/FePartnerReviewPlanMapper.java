package org.flowengine.partner.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.partner.infrastructure.persistence.FePartnerReviewPlanPO;

/**
 * 20261116-chenweihua
 * 伙伴复审计划 Mapper。纯 CRUD，无非平凡 SQL（契约 00 卷：零 XML、零裸 SQL）。
 */
@Mapper
public interface FePartnerReviewPlanMapper extends BaseMapper<FePartnerReviewPlanPO> {
}
