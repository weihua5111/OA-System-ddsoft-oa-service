package org.flowengine.infrastructure.pm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.flowengine.infrastructure.pm.persistence.PmChangePO;
import org.apache.ibatis.annotations.Mapper;

/** pm_change Mapper（ */
@Mapper
public interface PmChangeMapper extends BaseMapper<PmChangePO> {
}
