package org.flowengine.infrastructure.pm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.flowengine.infrastructure.pm.persistence.PmTagPO;
import org.apache.ibatis.annotations.Mapper;

/** pm_tag Mapper（ */
@Mapper
public interface PmTagMapper extends BaseMapper<PmTagPO> {
}
