package org.flowengine.partner.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.partner.infrastructure.persistence.FePartnerServiceTicketPO;

/**
 * 20261116-chenweihua
 * 服务工单 Mapper（fe_partner_service_ticket，迁移 40）。零 XML、零裸 SQL。
 */
@Mapper
public interface FePartnerServiceTicketMapper extends BaseMapper<FePartnerServiceTicketPO> {
}