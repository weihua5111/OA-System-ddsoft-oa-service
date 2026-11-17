package org.flowengine.partner.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.partner.infrastructure.persistence.FePartnerMessagePO;

/**
 * 20261116-chenweihua
 * 站内信 Mapper（fe_partner_message，迁移 50）。零 XML、零裸 SQL。
 */
@Mapper
public interface FePartnerMessageMapper extends BaseMapper<FePartnerMessagePO> {
}