package org.flowengine.partner.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.partner.infrastructure.persistence.FePartnerTrainingPlanPO;

/**
 * 20261116-chenweihua
 * 培训计划 Mapper（fe_partner_training_plan，零 XML、零裸 SQL）。
 */
@Mapper
public interface FePartnerTrainingPlanMapper extends BaseMapper<FePartnerTrainingPlanPO> {
}