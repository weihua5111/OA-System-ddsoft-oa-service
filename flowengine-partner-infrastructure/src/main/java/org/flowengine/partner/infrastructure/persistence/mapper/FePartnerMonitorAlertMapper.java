package org.flowengine.partner.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.partner.infrastructure.persistence.FePartnerMonitorAlertPO;

/**
 * 20261116-chenweihua
 * 持续监控告警 Mapper（fe_partner_monitor_alert，迁移 47）。零 XML、零裸 SQL。
 */
@Mapper
public interface FePartnerMonitorAlertMapper extends BaseMapper<FePartnerMonitorAlertPO> {
}