package org.flowengine.oaproject.task.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskRiskPO;

/**
 * 任务风险事件 Mapper（B-P2-01）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface CollabTaskRiskMapper extends BaseMapper<CollabTaskRiskPO> {
}