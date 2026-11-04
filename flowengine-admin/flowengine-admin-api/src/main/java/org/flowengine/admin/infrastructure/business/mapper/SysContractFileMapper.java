package org.flowengine.admin.infrastructure.business.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.flowengine.admin.domain.model.business.entity.SysContractFile;
import org.flowengine.common.mybatis.core.mapper.BaseMapperPlus;

/**
 * 合同附件Mapper
 *
 * <p>20261104-chenweihua：继承 BaseMapperPlus 取其 insertBatch，附件与主表分开存，
 * 保存合同时按整组附件一次批量落库；上传阶段不落库，避免产生无主附件。</p>
 */
@Mapper
public interface SysContractFileMapper extends BaseMapperPlus<SysContractFile, SysContractFile> {
}
