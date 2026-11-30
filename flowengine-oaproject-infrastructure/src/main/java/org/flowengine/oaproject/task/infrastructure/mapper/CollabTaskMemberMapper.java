package org.flowengine.oaproject.task.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskMemberPO;

/**
 * 任务协作者/成员 Mapper
 *
 */
@Mapper
public interface CollabTaskMemberMapper extends BaseMapper<CollabTaskMemberPO> {
}