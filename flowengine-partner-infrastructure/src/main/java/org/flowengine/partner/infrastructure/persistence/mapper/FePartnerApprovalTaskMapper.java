package org.flowengine.partner.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.partner.infrastructure.persistence.FePartnerApprovalTaskPO;

/**
 * 20261116-chenweihua
 * 统一审批待办 Mapper（fe_partner_approval_task，迁移 53）。零 XML、零裸 SQL。
 */
@Mapper
public interface FePartnerApprovalTaskMapper extends BaseMapper<FePartnerApprovalTaskPO> {
}