package org.flowengine.partner.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.partner.infrastructure.persistence.FePartnerSuccessorPlanPO;

/**
 * 20261116-chenweihua
 * 承接方案 Mapper（fe_partner_successor_plan，迁移 48）。零 XML、零裸 SQL。
 */
@Mapper
public interface FePartnerSuccessorPlanMapper extends BaseMapper<FePartnerSuccessorPlanPO> {
}