package org.flowengine.admin.infrastructure.business.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.flowengine.admin.domain.model.business.entity.SysContractPaymentRecord;
import org.flowengine.common.mybatis.core.mapper.BaseMapperPlus;

/**
 * 合同收付款记录Mapper
 */
@Mapper
public interface SysContractPaymentRecordMapper extends BaseMapperPlus<SysContractPaymentRecord, SysContractPaymentRecord> {
}
