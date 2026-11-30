package org.flowengine.oaproject.task.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskStatusConfigPO;

/**
 * 任务状态工作流配置（P2-02） Mapper
 *
 */
@Mapper
public interface CollabTaskStatusConfigMapper extends BaseMapper<CollabTaskStatusConfigPO> {
}
