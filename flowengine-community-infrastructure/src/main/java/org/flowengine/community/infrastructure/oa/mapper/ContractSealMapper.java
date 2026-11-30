package org.flowengine.community.infrastructure.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.community.infrastructure.oa.persistence.ContractSealPO;

/**
 * 合同用印 Mapper
 *
 */
@Mapper
public interface ContractSealMapper extends BaseMapper<ContractSealPO> {
}
