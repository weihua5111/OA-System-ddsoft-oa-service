package org.flowengine.partner.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.partner.infrastructure.persistence.FePartnerSellOutPO;

/**
 * fe_partner_sell_out Mapper（零 XML、零裸 SQL，契约 00 §4）。
 */
@Mapper
public interface FePartnerSellOutMapper extends BaseMapper<FePartnerSellOutPO> {
}