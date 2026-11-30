package org.flowengine.oaproject.task.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskChecklistPO;

/**
 * 任务事项 Mapper
 *
 */
@Mapper
public interface CollabTaskChecklistMapper extends BaseMapper<CollabTaskChecklistPO> {
}