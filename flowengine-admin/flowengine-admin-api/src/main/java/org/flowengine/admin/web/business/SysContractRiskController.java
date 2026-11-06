package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.admin.application.business.service.SysContractRiskAppService;
import org.flowengine.admin.domain.model.business.entity.SysContractRisk;
import org.flowengine.common.core.domain.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 合同风险预警（Tab9）
 *
 * <p>20261106-chenweihua 说明：</p>
 * <ul>
 *   <li><b>路径以前端为准</b>：与 {@code oa-web/src/views/_business/contract/contract/detail/
 *       components/ContractRiskTab.vue} 的数据来源逐条对齐，列表 / 分布 / 趋势 / 扫描各自独立端点。</li>
 *   <li><b>等级阈值在服务端唯一维护</b>：{@code POST /risk} 的 level 一律由服务端按
 *       probability × impact 与 20/15/10 阈值推导，不采信前端传值，见
 *       {@link SysContractRiskAppService#saveRisk}。</li>
 *   <li><b>权限只用已注册码</b>：查询类挂 {@code oa:contract:query}，写与删除挂
 *       {@code oa:contract:edit}——删一行风险不是删合同，挂 remove 会让经办人 403。</li>
 * </ul>
 */
@Validated
@RestController
@RequestMapping("/system/contract")
@RequiredArgsConstructor
public class SysContractRiskController {

    private final SysContractRiskAppService riskService;

    /** 某合同的全部风险，按创建时间倒序 */
    @SaCheckPermission("oa:contract:query")
    @GetMapping("/risk/{contractId:\\d+}")
    public R<List<SysContractRisk>> listRisks(@PathVariable Long contractId) {
        return R.ok(riskService.listRisks(contractId));
    }

    /** 风险详情：路径多一层 detail，避免与列表接口 {@code /risk/{contractId}} 同形抢参 */
    @SaCheckPermission("oa:contract:query")
    @GetMapping("/risk/detail/{id:\\d+}")
    public R<SysContractRisk> riskDetail(@PathVariable Long id) {
        return R.ok(riskService.getRiskDetail(id));
    }

    /** 保存风险：无 id 新增、有 id 整行覆盖；level 由服务端按阈值推导 */
    @SaCheckPermission("oa:contract:edit")
    @PostMapping("/risk")
    public R<Void> saveRisk(@RequestBody SysContractRisk risk) {
        riskService.saveRisk(risk);
        return R.ok();
    }

    @SaCheckPermission("oa:contract:edit")
    @DeleteMapping("/risk/{id:\\d+}")
    public R<Void> removeRisk(@PathVariable Long id) {
        riskService.removeRisk(id);
        return R.ok();
    }

    /** 风险统计七数：总数 / 极高 / 高 / 中 / 低 / 已解决 / 处理中 */
    @SaCheckPermission("oa:contract:query")
    @GetMapping("/risk/{contractId:\\d+}/stats")
    public R<SysContractRiskAppService.RiskStats> riskStats(@PathVariable Long contractId) {
        return R.ok(riskService.riskStats(contractId));
    }

    /** 风险分布：按类别分组的 count 与 percentage */
    @SaCheckPermission("oa:contract:query")
    @GetMapping("/risk/{contractId:\\d+}/distribution")
    public R<List<SysContractRiskAppService.DistributionItem>> riskDistribution(@PathVariable Long contractId) {
        return R.ok(riskService.distribution(contractId));
    }

    /** 风险趋势：近 12 个月 新增 / 解决 / 累计 */
    @SaCheckPermission("oa:contract:query")
    @GetMapping("/risk/{contractId:\\d+}/trend")
    public R<List<SysContractRiskAppService.TrendItem>> riskTrend(@PathVariable Long contractId) {
        return R.ok(riskService.trend(contractId));
    }

    /** 快捷标记解决：只动 status 与 resolve_date 两列 */
    @SaCheckPermission("oa:contract:edit")
    @PostMapping("/risk/{id:\\d+}/resolve")
    public R<Void> resolveRisk(@PathVariable Long id) {
        riskService.resolveRisk(id);
        return R.ok();
    }

    /** 自动识别候选风险（不落库）：按规则 + 合同实际数据扫出 candidates 与同类案例参考 */
    @SaCheckPermission("oa:contract:query")
    @GetMapping("/risk/{contractId:\\d+}/scan")
    public R<Map<String, Object>> scanRisks(@PathVariable Long contractId) {
        return R.ok(riskService.scan(contractId));
    }
}