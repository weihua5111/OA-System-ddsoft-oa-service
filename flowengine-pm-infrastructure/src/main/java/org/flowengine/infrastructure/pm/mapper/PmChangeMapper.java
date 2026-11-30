package org.flowengine.infrastructure.pm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.flowengine.pm.domain.model.entity.PmChange;
import org.apache.ibatis.annotations.Mapper;

/** pm_change Mapper（ */
@Mapper
public interface PmChangeMapper extends BaseMapper<PmChange> {
}
