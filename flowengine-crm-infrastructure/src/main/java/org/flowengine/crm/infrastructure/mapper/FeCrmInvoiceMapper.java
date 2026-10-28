package org.flowengine.crm.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmInvoicePO;

/**
 * 20261026-chenweihua
 * CRM 发票 Mapper。
 * 纯 CRUD，无非平凡 SQL，故不写注解 SQL（零 XML、零裸 SQL）。
 */
@Mapper
public interface FeCrmInvoiceMapper extends BaseMapper<FeCrmInvoicePO> {
}
