package org.flowengine.oaproject.task.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskAttachmentPO;

/**
 * 任务附件 Mapper。
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface CollabTaskAttachmentMapper extends BaseMapper<CollabTaskAttachmentPO> {
}