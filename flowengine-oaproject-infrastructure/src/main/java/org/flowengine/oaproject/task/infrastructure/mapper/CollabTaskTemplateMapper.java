package org.flowengine.oaproject.task.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskTemplatePO;

/**
 * 任务模板（P2-03，snapshot 含子树/检查项/默认值/日期偏移） Mapper
 *
 */
@Mapper
public interface CollabTaskTemplateMapper extends BaseMapper<CollabTaskTemplatePO> {
}
