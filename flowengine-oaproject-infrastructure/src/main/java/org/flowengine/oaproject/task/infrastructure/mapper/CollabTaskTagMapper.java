package org.flowengine.oaproject.task.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskTagPO;

/**
 * 任务-标签关联（P2-05） Mapper
 *
 */
@Mapper
public interface CollabTaskTagMapper extends BaseMapper<CollabTaskTagPO> {
}
