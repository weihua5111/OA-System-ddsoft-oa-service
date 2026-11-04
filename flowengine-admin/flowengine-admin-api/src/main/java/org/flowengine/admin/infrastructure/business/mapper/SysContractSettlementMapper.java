package org.flowengine.admin.infrastructure.business.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.flowengine.admin.domain.model.business.entity.SysContractSettlement;
import org.flowengine.common.mybatis.core.mapper.BaseMapperPlus;

/**
 * 合同结算Mapper
 */
@Mapper
public interface SysContractSettlementMapper extends BaseMapperPlus<SysContractSettlement, SysContractSettlement> {
}
