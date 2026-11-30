package org.flowengine.oaproject.task.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskSetPO;

/**
 * 项目内任务集/清单分组（P2-06） Mapper
 *
 */
@Mapper
public interface CollabTaskSetMapper extends BaseMapper<CollabTaskSetPO> {
}
