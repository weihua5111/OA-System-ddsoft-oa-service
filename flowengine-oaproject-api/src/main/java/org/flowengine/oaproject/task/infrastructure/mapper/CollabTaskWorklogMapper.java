package org.flowengine.oaproject.task.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskWorklogPO;

/**
 * 任务工时填报 Mapper（B-P1-04）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface CollabTaskWorklogMapper extends BaseMapper<CollabTaskWorklogPO> {
}