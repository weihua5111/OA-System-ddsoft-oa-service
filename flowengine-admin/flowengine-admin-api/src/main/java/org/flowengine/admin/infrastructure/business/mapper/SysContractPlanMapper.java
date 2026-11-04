package org.flowengine.admin.infrastructure.business.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.flowengine.admin.domain.model.business.entity.SysContractPlan;
import org.flowengine.common.mybatis.core.mapper.BaseMapperPlus;

/**
 * 合同收付款计划Mapper
 *
 * <p>20261104-chenweihua：继承 BaseMapperPlus 取其 insertBatch，一份合同的多个批次一次批量落库。</p>
 */
@Mapper
public interface SysContractPlanMapper extends BaseMapperPlus<SysContractPlan, SysContractPlan> {
}
