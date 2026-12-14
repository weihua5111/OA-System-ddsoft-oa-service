package org.flowengine.infrastructure.avue.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.infrastructure.avue.persistence.FeAvueBindingPO;

/**
 * 绑定关系 Mapper
 */
@Mapper
public interface FeAvueBindingMapper extends BaseMapper<FeAvueBindingPO> {
}
