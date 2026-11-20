package org.flowengine.oaproject.task.infrastructure.ct.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.flowengine.oaproject.task.infrastructure.ct.entity.CtStatusSchemePO;
import org.apache.ibatis.annotations.Mapper;

/**
 * ct_status_scheme Mapper（ct 重构 T0-02，复杂条件在 RepositoryImpl 用 LambdaQueryWrapper）
 */
@Mapper
public interface CtStatusSchemeMapper extends BaseMapper<CtStatusSchemePO> {
}
