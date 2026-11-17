package org.flowengine.partner.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.partner.infrastructure.persistence.FePartnerIdentityRegisterPO;

/**
 * 20261116-chenweihua
 * 门户注册申请 Mapper（fe_partner_identity_register，迁移 46）。零 XML、零裸 SQL。
 */
@Mapper
public interface FePartnerIdentityRegisterMapper extends BaseMapper<FePartnerIdentityRegisterPO> {
}