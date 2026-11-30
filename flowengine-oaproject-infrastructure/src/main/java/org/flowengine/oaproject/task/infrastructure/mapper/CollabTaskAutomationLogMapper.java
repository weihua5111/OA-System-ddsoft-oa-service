package org.flowengine.oaproject.task.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskAutomationLogPO;

/**
 * 自动化执行日志（P2-12） Mapper
 *
 */
@Mapper
public interface CollabTaskAutomationLogMapper extends BaseMapper<CollabTaskAutomationLogPO> {
}
