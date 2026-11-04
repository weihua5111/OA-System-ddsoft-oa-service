package org.flowengine.admin.infrastructure.business.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.flowengine.admin.domain.model.business.entity.SysContractWorkOrder;
import org.flowengine.common.mybatis.core.mapper.BaseMapperPlus;

/**
 * 合同工单Mapper
 */
@Mapper
public interface SysContractWorkOrderMapper extends BaseMapperPlus<SysContractWorkOrder, SysContractWorkOrder> {
}
