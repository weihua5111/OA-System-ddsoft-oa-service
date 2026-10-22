package org.flowengine.community.infrastructure.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.community.infrastructure.oa.persistence.ContractSealPO;

/**
 * 合同用印 Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface ContractSealMapper extends BaseMapper<ContractSealPO> {
}
