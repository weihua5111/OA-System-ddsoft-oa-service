package org.flowengine.oaproject.task.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskCostPO;

/**
 * 成本台账 Mapper（B-P4-02）
 *
 */
@Mapper
public interface CollabTaskCostMapper extends BaseMapper<CollabTaskCostPO> {
}