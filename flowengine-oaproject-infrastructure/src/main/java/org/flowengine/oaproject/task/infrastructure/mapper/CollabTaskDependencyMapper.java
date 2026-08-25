package org.flowengine.oaproject.task.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskDependencyPO;

/**
 * 任务依赖 Mapper（前驱/后继）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface CollabTaskDependencyMapper extends BaseMapper<CollabTaskDependencyPO> {
}