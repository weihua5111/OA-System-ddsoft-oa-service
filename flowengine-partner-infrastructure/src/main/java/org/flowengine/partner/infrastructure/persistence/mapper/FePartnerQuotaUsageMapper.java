package org.flowengine.partner.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.partner.infrastructure.persistence.FePartnerQuotaUsagePO;

/**
 * fe_partner_quota_usage Mapper（零 XML、零裸 SQL，契约 00 §4）。
 * 20261116-chenweihua。
 */
@Mapper
public interface FePartnerQuotaUsageMapper extends BaseMapper<FePartnerQuotaUsagePO> {
}
