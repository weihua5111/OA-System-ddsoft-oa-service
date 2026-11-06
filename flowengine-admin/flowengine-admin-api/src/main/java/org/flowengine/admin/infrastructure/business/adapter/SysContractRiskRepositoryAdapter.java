package org.flowengine.admin.infrastructure.business.adapter;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.flowengine.admin.domain.model.business.entity.SysContractRisk;
import org.flowengine.admin.domain.model.business.entity.SysContractRiskCase;
import org.flowengine.admin.domain.model.business.entity.SysContractRiskRule;
import org.flowengine.admin.domain.model.business.repository.SysContractRiskRepository;
import org.flowengine.admin.infrastructure.business.mapper.SysContractRiskAggRow;
import org.flowengine.admin.infrastructure.business.mapper.SysContractRiskCaseMapper;
import org.flowengine.admin.infrastructure.business.mapper.SysContractRiskMapper;
import org.flowengine.admin.infrastructure.business.mapper.SysContractRiskRuleMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

/**
 * 合同风险仓储适配器
 *
 * <p>20261106-chenweihua 实现约定与 {@code SysContractSubRepositoryAdapter} 一致：</p>
 * <ul>
 *   <li><b>读</b>：按合同ID取全量一条 {@code WHERE contract_id = ? AND del_flag = '0'}，
 *       命中 (contract_id, del_flag) 复合索引，不需要 XML 也不需要分页。</li>
 *   <li><b>全列覆盖更新用显式 set</b>：MP 的 updateById 默认忽略 null 字段，而风险行的
 *       应对方案、责任人、截止日期用户确实会清空再保存，走 updateById 就是「改了个寂寞」。</li>
 *   <li><b>部分更新另开方法</b>：resolve 只碰 status/resolve_date 两列，避免把整行覆盖语义
 *       混进快捷「解决」操作。</li>
 * </ul>
 *
 * <p>三个统计委托给 Mapper 的 XML 聚合方法（一条 FILTER SQL），本类不做任何内存二次累加。</p>
 */
@Repository
public class SysContractRiskRepositoryAdapter implements SysContractRiskRepository {

    private final SysContractRiskMapper riskMapper;
    private final SysContractRiskRuleMapper riskRuleMapper;
    private final SysContractRiskCaseMapper riskCaseMapper;

    public SysContractRiskRepositoryAdapter(SysContractRiskMapper riskMapper,
                                            SysContractRiskRuleMapper riskRuleMapper,
                                            SysContractRiskCaseMapper riskCaseMapper) {
        this.riskMapper = riskMapper;
        this.riskRuleMapper = riskRuleMapper;
        this.riskCaseMapper = riskCaseMapper;
    }

    // ==================== 风险 ====================

    @Override
    public List<SysContractRisk> findRisks(Long contractId) {
        return riskMapper.selectList(Wrappers.<SysContractRisk>lambdaQuery()
            .eq(SysContractRisk::getContractId, contractId)
            .orderByDesc(SysContractRisk::getCreateTime)
            .orderByDesc(SysContractRisk::getId));
    }

    @Override
    public SysContractRisk findRiskById(Long id) {
        return riskMapper.selectById(id);
    }

    @Override
    public void insertRisk(SysContractRisk risk) {
        riskMapper.insert(risk);
    }

    @Override
    public boolean updateRisk(SysContractRisk r) {
        return riskMapper.update(null, Wrappers.<SysContractRisk>lambdaUpdate()
            .eq(SysContractRisk::getId, r.getId())
            .set(SysContractRisk::getContractId, r.getContractId())
            .set(SysContractRisk::getTitle, r.getTitle())
            .set(SysContractRisk::getCategory, r.getCategory())
            .set(SysContractRisk::getLevel, r.getLevel())
            .set(SysContractRisk::getProbability, r.getProbability())
            .set(SysContractRisk::getImpact, r.getImpact())
            .set(SysContractRisk::getRiskValue, r.getRiskValue())
            .set(SysContractRisk::getDescription, r.getDescription())
            .set(SysContractRisk::getResponse, r.getResponse())
            .set(SysContractRisk::getStatus, r.getStatus())
            .set(SysContractRisk::getHandlerId, r.getHandlerId())
            .set(SysContractRisk::getHandlerName, r.getHandlerName())
            .set(SysContractRisk::getDueDate, r.getDueDate())
            .set(SysContractRisk::getRemark, r.getRemark())) > 0;
    }

    @Override
    public boolean updateRiskResolve(Long id, String status, LocalDate resolveDate) {
        return riskMapper.update(null, Wrappers.<SysContractRisk>lambdaUpdate()
            .eq(SysContractRisk::getId, id)
            .set(SysContractRisk::getStatus, status)
            .set(SysContractRisk::getResolveDate, resolveDate)) > 0;
    }

    @Override
    public int deleteRiskById(Long id) {
        return riskMapper.deleteById(id);
    }

    // ==================== 统计 ====================

    @Override
    public SysContractRiskAggRow.Stats selectRiskStats(Long contractId) {
        return riskMapper.selectRiskStats(contractId);
    }

    @Override
    public List<SysContractRiskAggRow.Distribution> selectDistribution(Long contractId) {
        return riskMapper.selectDistribution(contractId);
    }

    @Override
    public List<SysContractRiskAggRow.Trend> selectTrend(Long contractId, LocalDate fromDate) {
        return riskMapper.selectTrend(contractId, fromDate);
    }

    // ==================== 规则 / 案例 ====================

    @Override
    public List<SysContractRiskRule> findEnabledRules() {
        return riskRuleMapper.selectList(Wrappers.<SysContractRiskRule>lambdaQuery()
            .eq(SysContractRiskRule::getEnable, SysContractRiskRule.ENABLE_ON)
            .orderByAsc(SysContractRiskRule::getId));
    }

    @Override
    public List<SysContractRiskCase> findTopCases(String category, int limit) {
        return riskCaseMapper.selectList(Wrappers.<SysContractRiskCase>lambdaQuery()
            .eq(SysContractRiskCase::getCategory, category)
            .orderByDesc(SysContractRiskCase::getUseCount)
            .last("LIMIT " + limit));
    }
}