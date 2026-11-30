package org.flowengine.oaproject.task.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskAutomationPO;

/**
 * 自动化规则（P2-12） Mapper
 *
 */
@Mapper
public interface CollabTaskAutomationMapper extends BaseMapper<CollabTaskAutomationPO> {
}
