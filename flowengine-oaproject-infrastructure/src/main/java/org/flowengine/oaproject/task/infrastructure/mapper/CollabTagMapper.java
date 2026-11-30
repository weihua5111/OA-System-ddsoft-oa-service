package org.flowengine.oaproject.task.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTagPO;

/**
 * 标签字典（P2-05） Mapper
 *
 */
@Mapper
public interface CollabTagMapper extends BaseMapper<CollabTagPO> {
}
