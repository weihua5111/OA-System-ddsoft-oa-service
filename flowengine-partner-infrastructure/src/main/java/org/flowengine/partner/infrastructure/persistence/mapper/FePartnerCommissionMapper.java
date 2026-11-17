package org.flowengine.partner.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.partner.infrastructure.persistence.FePartnerCommissionPO;

/**
 * fe_partner_commission Mapper（零 XML、零裸 SQL，契约 00 §4）。
 * 20261116-chenweihua。
 */
@Mapper
public interface FePartnerCommissionMapper extends BaseMapper<FePartnerCommissionPO> {
}