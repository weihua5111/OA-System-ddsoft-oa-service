package org.flowengine.admin.infrastructure.business.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.flowengine.admin.domain.model.business.entity.SysContractWorkOrderReply;
import org.flowengine.common.mybatis.core.mapper.BaseMapperPlus;

/**
 * 合同工单回复Mapper
 */
@Mapper
public interface SysContractWorkOrderReplyMapper extends BaseMapperPlus<SysContractWorkOrderReply, SysContractWorkOrderReply> {
}
