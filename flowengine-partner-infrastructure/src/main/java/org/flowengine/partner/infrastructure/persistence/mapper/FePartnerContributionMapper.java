package org.flowengine.partner.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.partner.infrastructure.persistence.FePartnerContributionPO;

/**
 * 20261116-chenweihua
 * 伙伴采购贡献 Mapper（fe_partner_contribution，迁移 55）。零 XML、零裸 SQL。
 */
@Mapper
public interface FePartnerContributionMapper extends BaseMapper<FePartnerContributionPO> {
}