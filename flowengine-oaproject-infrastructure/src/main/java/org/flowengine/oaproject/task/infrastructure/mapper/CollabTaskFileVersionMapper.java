package org.flowengine.oaproject.task.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskFileVersionPO;

/**
 * 文件版本 Mapper（B-P3-05）
 *
 */
@Mapper
public interface CollabTaskFileVersionMapper extends BaseMapper<CollabTaskFileVersionPO> {
}