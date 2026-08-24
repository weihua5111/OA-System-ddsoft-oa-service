package org.flowengine.oaproject.task.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskRecurrencePO;

/**
 * 周期任务 Mapper（B-P2-06）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface CollabTaskRecurrenceMapper extends BaseMapper<CollabTaskRecurrencePO> {
}