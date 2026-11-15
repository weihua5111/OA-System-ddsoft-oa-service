package org.flowengine.oaproject.task.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskFormPO;

/**
 * 公开任务收集表单（P2-15） Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface CollabTaskFormMapper extends BaseMapper<CollabTaskFormPO> {
}
