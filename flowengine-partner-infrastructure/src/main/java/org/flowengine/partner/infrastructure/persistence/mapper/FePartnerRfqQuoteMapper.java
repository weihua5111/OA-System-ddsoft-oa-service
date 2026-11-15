package org.flowengine.partner.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.partner.infrastructure.persistence.FePartnerRfqQuotePO;

/**
 * fe_partner_rfq_quote Mapper（零 XML、零裸 SQL，契约 00 §4）。
 */
@Mapper
public interface FePartnerRfqQuoteMapper extends BaseMapper<FePartnerRfqQuotePO> {
}