package org.flowengine.oaproject.task.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskLogPO;

/**
 * 任务操作日志 Mapper（审计级）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface CollabTaskLogMapper extends BaseMapper<CollabTaskLogPO> {
}