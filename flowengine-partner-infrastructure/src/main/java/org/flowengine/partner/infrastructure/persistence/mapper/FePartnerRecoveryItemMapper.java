package org.flowengine.partner.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.partner.infrastructure.persistence.FePartnerRecoveryItemPO;

/**
 * 20261116-chenweihua
 * 资产回收项 Mapper（fe_partner_recovery_item，迁移 48）。零 XML、零裸 SQL。
 */
@Mapper
public interface FePartnerRecoveryItemMapper extends BaseMapper<FePartnerRecoveryItemPO> {
}