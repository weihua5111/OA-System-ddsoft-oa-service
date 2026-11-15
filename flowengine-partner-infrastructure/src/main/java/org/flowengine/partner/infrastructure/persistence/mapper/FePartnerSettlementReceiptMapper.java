package org.flowengine.partner.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.partner.infrastructure.persistence.FePartnerSettlementReceiptPO;

/**
 * fe_partner_settlement_receipt Mapper（零 XML、零裸 SQL，契约 00 §4）。
 */
@Mapper
public interface FePartnerSettlementReceiptMapper extends BaseMapper<FePartnerSettlementReceiptPO> {
}