package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.admin.application.business.service.SysContractDisputeAppService;
import org.flowengine.admin.domain.model.business.entity.SysContractCaseProgress;
import org.flowengine.admin.domain.model.business.entity.SysContractDispute;
import org.flowengine.admin.domain.model.business.entity.SysContractEvidence;
import org.flowengine.common.core.domain.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 合同纠纷案件（Tab23）
 *
 * <p>20261106-chenweihua 说明：</p>
 * <ul>
 *   <li><b>路径以前端为准</b>：与 {@code oa-web/src/views/_business/contract/contract/detail/
 *       components/ContractDisputeTab.vue} 的数据来源逐条对齐，纠纷 / 证据 / 进度三组子资源各自独立。</li>
 *   <li><b>删除纠纷级联删证据与进度</b>：事务在
 *       {@link SysContractDisputeAppService#removeDispute} 内，Controller 只暴露业务语义。</li>
 *   <li><b>证据文件本体</b>走 {@code POST /system/contract/file/upload}（魔数校验 + UUID 存盘名），
 *       本组接口只登记 {@code file_path/file_name/file_size} 等业务元数据。</li>
 *   <li><b>权限</b>：查询挂 {@code oa:contract:query}，写与删除挂 {@code oa:contract:edit}。</li>
 * </ul>
 */
@Validated
@RestController
@RequestMapping("/system/contract")
@RequiredArgsConstructor
public class SysContractDisputeController {

    private final SysContractDisputeAppService disputeService;

    // ==================== 纠纷 ====================

    /** 某合同的全部纠纷 */
    @SaCheckPermission("oa:contract:query")
    @GetMapping("/dispute/{contractId:\\d+}")
    public R<List<SysContractDispute>> listDisputes(@PathVariable Long contractId) {
        return R.ok(disputeService.listDisputes(contractId));
    }

    /** 纠纷详情：多一层 detail，避免与列表接口 {@code /dispute/{contractId}} 同形抢参 */
    @SaCheckPermission("oa:contract:query")
    @GetMapping("/dispute/detail/{id:\\d+}")
    public R<SysContractDispute> disputeDetail(@PathVariable Long id) {
        return R.ok(disputeService.disputeDetail(id));
    }

    /** 保存纠纷：无 id 新增（自动生成 LF+yyyyMMdd+3 位单号），有 id 整行覆盖 */
    @SaCheckPermission("oa:contract:edit")
    @PostMapping("/dispute")
    public R<Void> saveDispute(@RequestBody SysContractDispute dispute) {
        disputeService.saveDispute(dispute);
        return R.ok();
    }

    /** 删除纠纷并级联删除其证据与进度 */
    @SaCheckPermission("oa:contract:edit")
    @DeleteMapping("/dispute/{id:\\d+}")
    public R<Void> removeDispute(@PathVariable Long id) {
        disputeService.removeDispute(id);
        return R.ok();
    }

    /** 纠纷统计卡（列表/新建抽屉共用的六数） */
    @SaCheckPermission("oa:contract:query")
    @GetMapping("/dispute/{contractId:\\d+}/stats")
    public R<SysContractDisputeAppService.DisputeStats> disputeStats(@PathVariable Long contractId) {
        return R.ok(disputeService.disputeStats(contractId));
    }

    // ==================== 证据 ====================

    /** 某纠纷的证据列表（front 的 evidenceMap 按需拉取，不再组件内聚合） */
    @SaCheckPermission("oa:contract:query")
    @GetMapping("/evidence/{disputeId:\\d+}")
    public R<List<SysContractEvidence>> listEvidences(@PathVariable Long disputeId) {
        return R.ok(disputeService.listEvidences(disputeId));
    }

    @SaCheckPermission("oa:contract:edit")
    @PostMapping("/evidence")
    public R<Void> saveEvidence(@RequestBody SysContractEvidence evidence) {
        disputeService.saveEvidence(evidence);
        return R.ok();
    }

    @SaCheckPermission("oa:contract:edit")
    @DeleteMapping("/evidence/{id:\\d+}")
    public R<Void> removeEvidence(@PathVariable Long id) {
        disputeService.removeEvidence(id);
        return R.ok();
    }

    // ==================== 进度 ====================

    /** 某纠纷的进度时间轴（按进度日期正序渲染） */
    @SaCheckPermission("oa:contract:query")
    @GetMapping("/caseProgress/{disputeId:\\d+}")
    public R<List<SysContractCaseProgress>> listCaseProgresses(@PathVariable Long disputeId) {
        return R.ok(disputeService.listCaseProgresses(disputeId));
    }

    @SaCheckPermission("oa:contract:edit")
    @PostMapping("/caseProgress")
    public R<Void> saveCaseProgress(@RequestBody SysContractCaseProgress progress) {
        disputeService.saveCaseProgress(progress);
        return R.ok();
    }

    @SaCheckPermission("oa:contract:edit")
    @DeleteMapping("/caseProgress/{id:\\d+}")
    public R<Void> removeCaseProgress(@PathVariable Long id) {
        disputeService.removeCaseProgress(id);
        return R.ok();
    }
}