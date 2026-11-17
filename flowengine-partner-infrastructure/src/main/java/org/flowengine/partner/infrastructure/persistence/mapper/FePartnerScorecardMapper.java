package org.flowengine.partner.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.partner.infrastructure.persistence.FePartnerScorecardPO;

/**
 * 20261116-chenweihua
 * 绩效记分卡 Mapper（fe_partner_scorecard，迁移 39）。零 XML、零裸 SQL。
 */
@Mapper
public interface FePartnerScorecardMapper extends BaseMapper<FePartnerScorecardPO> {
}
