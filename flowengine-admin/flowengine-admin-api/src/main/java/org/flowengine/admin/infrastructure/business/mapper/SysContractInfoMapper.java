package org.flowengine.admin.infrastructure.business.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.admin.domain.model.business.entity.SysContractInfo;

import java.util.List;

/**
 * 合同信息Mapper
 *
 * <p>20261104-chenweihua：原有的三条裸 SQL 均写成 del_flag = 0，而该列是 varchar(2)，
 * PostgreSQL 下 varchar 与 integer 比较直接报错，且 SELECT * 违反规范；
 * 条件查询改由仓储层用 LambdaQueryWrapper 方法引用拼装，故此处只保留 BaseMapper。</p>
 *
 * <p>下面的统计方法都是「一条 SQL 出一张卡」的聚合，SQL 见 SysContractInfoMapper.xml；
 * 用 FILTER 子句在同一次扫描里出多个口径，替代按指标各查一遍。</p>
 */
@Mapper
public interface SysContractInfoMapper extends BaseMapper<SysContractInfo> {

    /** 合同首页六张卡片计数（一次扫描出全部口径） */
    SysContractAggRow.Dashboard selectDashboardCounts(@Param("userId") Long userId);

    /** 按状态分组的合同数与金额合计 */
    List<SysContractAggRow.StatusAmount> selectStatusAmounts();

    /** 本年度指定季度的收付金额（按付款计划 task_time 归属季度） */
    SysContractAggRow.PriceAmount selectPriceAmounts(@Param("quarter") int quarter);

    /** 指定年度按签约月分组的合同数（缺月不返回，由调用方补 0） */
    List<SysContractAggRow.MonthCount> selectMonthCounts(@Param("year") int year);

    /** 指定年度按收付类型分组的计划达成情况 */
    List<SysContractAggRow.PlanStat> selectPlanStats(@Param("year") int year);

    /** 指定年度采购合同总数与其中正常履约数 */
    SysContractAggRow.ContractStat selectPurchaseStats(@Param("year") int year);
}
