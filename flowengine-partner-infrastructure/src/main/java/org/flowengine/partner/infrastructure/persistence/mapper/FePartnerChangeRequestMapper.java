package org.flowengine.partner.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.partner.infrastructure.persistence.FePartnerChangeRequestPO;

/**
 * 20261116-chenweihua
 * 变更申请 Mapper（fe_partner_change_request，迁移 52）。零 XML、零裸 SQL。
 */
@Mapper
public interface FePartnerChangeRequestMapper extends BaseMapper<FePartnerChangeRequestPO> {
}