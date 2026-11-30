package org.flowengine.oaproject.task.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskMetricDailyPO;

/**
 * 任务度量每日快照（P2-10） Mapper
 *
 */
@Mapper
public interface CollabTaskMetricDailyMapper extends BaseMapper<CollabTaskMetricDailyPO> {
}
