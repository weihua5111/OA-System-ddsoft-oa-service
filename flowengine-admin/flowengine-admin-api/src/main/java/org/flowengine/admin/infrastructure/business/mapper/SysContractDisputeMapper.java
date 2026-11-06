package org.flowengine.admin.infrastructure.business.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.admin.domain.model.business.entity.SysContractDispute;

/**
 * 合同纠纷Mapper
 *
 * <p>20261106-chenweihua 单行读写走 MyBatis-Plus 条件构造器（同子资源族），只有「案件概览
 * 多口径」一条聚合走 XML（同主表/风险 Mapper 的 FILTER 手法），见 SysContractDisputeMapper.xml。</p>
 */
@Mapper
public interface SysContractDisputeMapper extends BaseMapper<SysContractDispute> {

    /** 某合同纠纷统计（total/negotiating/litigating/arbitrating/closed/金额合计），一条 FILTER SQL */
    SysContractDisputeAggRow.Stats selectDisputeStats(@Param("contractId") Long contractId);
}