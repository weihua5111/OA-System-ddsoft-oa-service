package org.flowengine.admin.infrastructure.business.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.flowengine.admin.domain.model.business.entity.SysContractChange;
import org.flowengine.common.mybatis.core.mapper.BaseMapperPlus;

/**
 * 合同变更申请Mapper
 */
@Mapper
public interface SysContractChangeMapper extends BaseMapperPlus<SysContractChange, SysContractChange> {
}
