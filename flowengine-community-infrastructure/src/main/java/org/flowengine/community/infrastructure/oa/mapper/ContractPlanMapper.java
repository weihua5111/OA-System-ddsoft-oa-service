package org.flowengine.community.infrastructure.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.community.infrastructure.oa.persistence.ContractPlanPO;

/**
 * 合同收付计划 Mapper
 *
 */
@Mapper
public interface ContractPlanMapper extends BaseMapper<ContractPlanPO> {
}
