package org.flowengine.infrastructure.avue.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.avue.domain.model.entity.FreeFlowTask;

/**
 * 自由流任务 Mapper
 * 20261003-chenweihua：同包约定，单表 CRUD 由 BaseMapper 提供。
 */
@Mapper
public interface FreeFlowTaskMapper extends BaseMapper<FreeFlowTask> {
}
