package org.flowengine.oaproject.task.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskViewPO;

/**
 * 用户保存的筛选视图（P3-08） Mapper
 *
 */
@Mapper
public interface CollabTaskViewMapper extends BaseMapper<CollabTaskViewPO> {
}
