package org.flowengine.partner.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.partner.infrastructure.persistence.FePartnerExitCasePO;

/**
 * 20261116-chenweihua
 * 退出案件 Mapper（fe_partner_exit_case，迁移 48）。零 XML、零裸 SQL。
 */
@Mapper
public interface FePartnerExitCaseMapper extends BaseMapper<FePartnerExitCasePO> {
}