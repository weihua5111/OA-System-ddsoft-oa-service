package org.flowengine.oaproject.task.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.oaproject.task.infrastructure.entity.CollabCalendarEventPO;

/**
 * 宿主 OA 日历事件 Mapper（P2-15 任务→日程同步集成点）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface CollabCalendarEventMapper extends BaseMapper<CollabCalendarEventPO> {
}