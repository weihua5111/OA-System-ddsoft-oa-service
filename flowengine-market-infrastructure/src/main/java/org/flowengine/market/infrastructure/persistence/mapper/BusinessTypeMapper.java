package org.flowengine.market.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.market.infrastructure.persistence.BusinessTypePO;

/**
 * 业务类型Mapper
 *
 * @author 陈伟华
 */
@Mapper
public interface BusinessTypeMapper extends BaseMapper<BusinessTypePO> {
}
