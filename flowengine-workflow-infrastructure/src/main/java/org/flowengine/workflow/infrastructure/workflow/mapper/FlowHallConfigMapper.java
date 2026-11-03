package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.FlowHallConfigPO;

/**
 * 流程「使用帮助」配置数据访问接口。
 *
 * 依赖：FlowHallConfigPO
 * 被依赖：FlowHallConfigRepositoryAdapter
 * 约束：只继承 BaseMapper，零 XML、零手写 SQL —— 唯一的查询走 LambdaQueryWrapper，
 *       命中 uq_fe_wf_hall_config_def 部分唯一索引（tenant_id + definition_id）
 *
 * 20261104-chenweihua
 */
@Mapper
public interface FlowHallConfigMapper extends BaseMapper<FlowHallConfigPO> {
}
