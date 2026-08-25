package org.flowengine.oaproject.task.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskSegmentPO;

/**
 * 任务拆分段 Mapper（B-P2-06）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface CollabTaskSegmentMapper extends BaseMapper<CollabTaskSegmentPO> {
}