package org.flowengine.infrastructure.pm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.flowengine.pm.domain.model.entity.PmTask;
import org.apache.ibatis.annotations.Mapper;

/**
 * 项目任务 Mapper（20261206-chenweihua：实际读写 collab_task，pm_task 表已随迁移删除）。
 *
 * <p>实体 {@link PmTask} 与任务中心共用 collab_task 一行，PM 专有字段落在 pm_ 扩展列。
 */
@Mapper
public interface PmTaskMapper extends BaseMapper<PmTask> {
}
