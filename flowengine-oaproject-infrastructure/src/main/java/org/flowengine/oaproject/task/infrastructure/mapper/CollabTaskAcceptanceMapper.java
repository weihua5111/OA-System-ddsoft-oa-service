package org.flowengine.oaproject.task.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskAcceptancePO;

/**
 * 任务验收单 Mapper（B-P1-01）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface CollabTaskAcceptanceMapper extends BaseMapper<CollabTaskAcceptancePO> {
}