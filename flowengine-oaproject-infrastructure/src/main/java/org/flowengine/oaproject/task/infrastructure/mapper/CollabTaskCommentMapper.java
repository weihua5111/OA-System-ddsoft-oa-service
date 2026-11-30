package org.flowengine.oaproject.task.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskCommentPO;

/**
 * 任务评论 Mapper。
 *
 */
@Mapper
public interface CollabTaskCommentMapper extends BaseMapper<CollabTaskCommentPO> {
}