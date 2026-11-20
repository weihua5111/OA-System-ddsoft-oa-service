package org.flowengine.oaproject.task.infrastructure.ct.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.flowengine.oaproject.task.infrastructure.ct.entity.CtAutomationLogPO;
import org.apache.ibatis.annotations.Mapper;

/**
 * ct_automation_log Mapper（ct 重构 T0-02，复杂条件在 RepositoryImpl 用 LambdaQueryWrapper）
 */
@Mapper
public interface CtAutomationLogMapper extends BaseMapper<CtAutomationLogPO> {
}
