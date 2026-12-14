package org.flowengine.infrastructure.avue.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.infrastructure.avue.persistence.AvueFieldRefPO;

/**
 * 列数据引用 Mapper
 */
@Mapper
public interface AvueFieldRefMapper extends BaseMapper<AvueFieldRefPO> {
}
