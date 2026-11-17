package org.flowengine.partner.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.partner.infrastructure.persistence.FePartnerAuditPlanPO;

/**
 * 20261116-chenweihua
 * 审核计划 Mapper（fe_partner_audit_plan，迁移 47）。零 XML、零裸 SQL。
 */
@Mapper
public interface FePartnerAuditPlanMapper extends BaseMapper<FePartnerAuditPlanPO> {
}