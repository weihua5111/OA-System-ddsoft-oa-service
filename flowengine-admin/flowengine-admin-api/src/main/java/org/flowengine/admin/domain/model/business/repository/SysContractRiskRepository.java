package org.flowengine.admin.domain.model.business.repository;

import org.flowengine.admin.domain.model.business.entity.SysContractRisk;
import org.flowengine.admin.domain.model.business.entity.SysContractRiskCase;
import org.flowengine.admin.domain.model.business.entity.SysContractRiskRule;
import org.flowengine.admin.infrastructure.business.mapper.SysContractRiskAggRow;

import java.time.LocalDate;
import java.util.List;

/**
 * 合同风险仓储（风险 / 规则 / 案例）
 *
 * <p>20261106-chenweihua 命名沿用本仓既有约定：findX / findXById / insertX / updateX / deleteXById。
 * 风险行量级是「一个合同几十条」，读方法同样按合同ID取全量、不做分页。</p>
 *
 * <p>三个统计（stats/distribution/trend）是唯一发 SQL 聚合的地方，参考主表 Mapper 的
 * COUNT(*) FILTER 手法一条 SQL 出齐（见 SysContractRiskMapper.xml），不允许在循环里逐条
 * 查询后再累加——那既慢又会把口径拆散。</p>
 */
public interface SysContractRiskRepository {

    // ==================== 风险 ====================

    /** 某合同的全部风险，按创建时间倒序 */
    List<SysContractRisk> findRisks(Long contractId);

    SysContractRisk findRiskById(Long id);

    void insertRisk(SysContractRisk risk);

    /** 全列覆盖更新（含 null），主键取自入参 */
    boolean updateRisk(SysContractRisk risk);

    /**
     * 只写 status 与 resolve_date 两列：解决方案/责任人等其余信息由整行保存维护，
     * 快捷「解决」按钮不能把没进请求体的描述、应对方案清成空（同任务状态流转口径）。
     */
    boolean updateRiskResolve(Long id, String status, LocalDate resolveDate);

    int deleteRiskById(Long id);

    // ==================== 统计（一条 FILTER SQL 出齐，见 SysContractRiskMapper.xml） ====================

    /** 七数：total / extreme / high / medium / low / resolved / handling */
    SysContractRiskAggRow.Stats selectRiskStats(Long contractId);

    /** 按类别分组的风险数与占比（percentage 在应用层按总数补齐） */
    List<SysContractRiskAggRow.Distribution> selectDistribution(Long contractId);

    /** 近 12 月逐月新增/解决数（缺月不返回，应用层补 0 后累加 total） */
    List<SysContractRiskAggRow.Trend> selectTrend(Long contractId, LocalDate fromDate);

    // ==================== 规则 / 案例（scan 数据源） ====================

    /** 全部启用的风险识别规则（enable = '1'），scan 按条件类型逐条比对 */
    List<SysContractRiskRule> findEnabledRules();

    /** 指定类别的前 N 条案例（按使用次数倒序），scan 时作为同类处置参考返回 */
    List<SysContractRiskCase> findTopCases(String category, int limit);
}