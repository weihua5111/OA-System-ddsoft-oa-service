package org.flowengine.oaproject.task.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskReadPO;

/**
 * 任务按人阅读回执 Mapper（P1-06）
 *
 */
@Mapper
public interface CollabTaskReadMapper extends BaseMapper<CollabTaskReadPO> {
}