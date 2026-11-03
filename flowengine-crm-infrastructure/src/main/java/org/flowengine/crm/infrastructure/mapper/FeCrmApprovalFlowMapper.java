package org.flowengine.crm.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmApprovalFlowPO;
import org.apache.ibatis.annotations.Mapper;

/**
 * 20261104-chenweihua
 * CRM 审批动作流水 Mapper（fe_crm_approval_flow）。
 *
 * <p>零 XML、零裸 SQL：条件全部在仓储实现里用 LambdaQueryWrapper 拼装。
 */
@Mapper
public interface FeCrmApprovalFlowMapper extends BaseMapper<FeCrmApprovalFlowPO> {
}
