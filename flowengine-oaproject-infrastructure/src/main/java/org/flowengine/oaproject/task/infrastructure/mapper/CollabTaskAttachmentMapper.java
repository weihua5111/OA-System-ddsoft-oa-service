package org.flowengine.oaproject.task.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskAttachmentPO;

/**
 * 任务附件 Mapper。
 *
 */
@Mapper
public interface CollabTaskAttachmentMapper extends BaseMapper<CollabTaskAttachmentPO> {
}