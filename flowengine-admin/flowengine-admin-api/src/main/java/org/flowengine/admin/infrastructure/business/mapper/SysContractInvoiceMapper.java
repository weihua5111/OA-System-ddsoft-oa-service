package org.flowengine.admin.infrastructure.business.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.flowengine.admin.domain.model.business.entity.SysContractInvoice;
import org.flowengine.common.mybatis.core.mapper.BaseMapperPlus;

/**
 * 合同发票Mapper
 *
 * <p>20261104-chenweihua 无 XML：六组子资源全部是「按合同ID取列表 + 单条增删改」，
 * MyBatis-Plus 的条件构造器够用，写 XML 只是把同一件事抄两遍。</p>
 */
@Mapper
public interface SysContractInvoiceMapper extends BaseMapperPlus<SysContractInvoice, SysContractInvoice> {
}
