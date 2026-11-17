package org.flowengine.partner.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.partner.infrastructure.persistence.FePartnerFinancePO;

/**
 * 20261116-chenweihua
 * 伙伴财务快照 Mapper（fe_partner_finance，迁移 54）。零 XML、零裸 SQL。
 */
@Mapper
public interface FePartnerFinanceMapper extends BaseMapper<FePartnerFinancePO> {
}