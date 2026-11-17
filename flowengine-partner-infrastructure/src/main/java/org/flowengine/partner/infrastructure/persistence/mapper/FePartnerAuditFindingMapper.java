package org.flowengine.partner.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.partner.infrastructure.persistence.FePartnerAuditFindingPO;

/**
 * 20261116-chenweihua
 * 审核发现项 Mapper（fe_partner_audit_finding，迁移 47）。零 XML、零裸 SQL。
 */
@Mapper
public interface FePartnerAuditFindingMapper extends BaseMapper<FePartnerAuditFindingPO> {
}