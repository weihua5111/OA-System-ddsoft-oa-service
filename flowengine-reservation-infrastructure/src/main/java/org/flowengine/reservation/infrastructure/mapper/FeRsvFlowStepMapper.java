package org.flowengine.reservation.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.reservation.infrastructure.persistence.FeRsvFlowStepPO;

/**
 * 流程步骤 Mapper。
 * 20261007-chenweihua：按 template_id 批量删除用 LambdaWrapper 实现，无需注解 SQL。
 */
@Mapper
public interface FeRsvFlowStepMapper extends BaseMapper<FeRsvFlowStepPO> {
}