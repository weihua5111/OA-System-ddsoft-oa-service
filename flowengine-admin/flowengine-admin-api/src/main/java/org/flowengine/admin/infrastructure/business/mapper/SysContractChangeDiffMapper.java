package org.flowengine.admin.infrastructure.business.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.flowengine.admin.domain.model.business.entity.SysContractChangeDiff;
import org.flowengine.common.mybatis.core.mapper.BaseMapperPlus;

/**
 * 合同变更差异Mapper
 */
@Mapper
public interface SysContractChangeDiffMapper extends BaseMapperPlus<SysContractChangeDiff, SysContractChangeDiff> {
}
