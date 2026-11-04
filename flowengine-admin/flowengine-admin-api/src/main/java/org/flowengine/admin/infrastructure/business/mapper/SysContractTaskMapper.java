package org.flowengine.admin.infrastructure.business.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.flowengine.admin.domain.model.business.entity.SysContractTask;
import org.flowengine.common.mybatis.core.mapper.BaseMapperPlus;

/**
 * 合同任务Mapper
 */
@Mapper
public interface SysContractTaskMapper extends BaseMapperPlus<SysContractTask, SysContractTask> {
}
