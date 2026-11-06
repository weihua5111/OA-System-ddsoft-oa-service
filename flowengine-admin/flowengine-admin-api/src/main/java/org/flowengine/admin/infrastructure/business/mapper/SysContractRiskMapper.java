package org.flowengine.admin.infrastructure.business.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.admin.domain.model.business.entity.SysContractRisk;

import java.time.LocalDate;
import java.util.List;

/**
 * 合同风险Mapper
 *
 * <p>20261106-chenweihua 单行读写走 MyBatis-Plus 条件构造器（同子资源族），只有三个
 * 「一次扫描出多口径」的聚合走 XML（同主表 Mapper 的 FILTER 手法），见
 * SysContractRiskMapper.xml：filter 子句在 PG 一次扫描里出全部口径，替代逐指标查一遍。</p>
 */
@Mapper
public interface SysContractRiskMapper extends BaseMapper<SysContractRisk> {

    /** 某合同风险七数（total/extreme/high/medium/low/resolved/handling），一条 FILTER SQL */
    SysContractRiskAggRow.Stats selectRiskStats(@Param("contractId") Long contractId);

    /** 某合同按类别分组的风险数（缺类别不返回，由调用方补 0） */
    List<SysContractRiskAggRow.Distribution> selectDistribution(@Param("contractId") Long contractId);

    /**
     * 某合同近 12 个月的逐月新增/解决数。
     *
     * <p>新增按 create_time 归属月份、解决按 resolve_date 归属月份，两条口径 UNION ALL
     * 后在内存逐月累加（totalRisks 为截至该月的累计风险数）。为一条 aggregation SQL 出双口径
     * 的真值，避免前端折线图「当月解决了却不在当月」的错位。</p>
     */
    List<SysContractRiskAggRow.Trend> selectTrend(@Param("contractId") Long contractId,
                                                  @Param("fromDate") LocalDate fromDate);
}