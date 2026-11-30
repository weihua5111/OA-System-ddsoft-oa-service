package org.flowengine.oaproject.task.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskNotifyPO;

/**
 * 通知记录 Mapper（B-P3-02）
 *
 */
@Mapper
public interface CollabTaskNotifyMapper extends BaseMapper<CollabTaskNotifyPO> {
}