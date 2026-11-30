package org.flowengine.oaproject.task.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskWorklogPO;

/**
 * 任务工时填报 Mapper（B-P1-04）
 *
 */
@Mapper
public interface CollabTaskWorklogMapper extends BaseMapper<CollabTaskWorklogPO> {
}