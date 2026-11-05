package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.admin.application.business.dto.SysContractSubBo;
import org.flowengine.admin.application.business.service.SysContractSubAppService;
import org.flowengine.admin.domain.model.business.entity.SysContractChange;
import org.flowengine.admin.domain.model.business.entity.SysContractInvoice;
import org.flowengine.admin.domain.model.business.entity.SysContractPaymentRecord;
import org.flowengine.admin.domain.model.business.entity.SysContractSettlement;
import org.flowengine.admin.domain.model.business.entity.SysContractTask;
import org.flowengine.admin.domain.model.business.entity.SysContractTaskComment;
import org.flowengine.admin.domain.model.business.entity.SysContractWorkOrder;
import org.flowengine.admin.domain.model.business.entity.SysContractWorkOrderReply;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 合同子资源（发票 / 任务与评论 / 工单与回复 / 变更 / 结算 / 收付款记录）
 *
 * <p>20261104-chenweihua 说明：</p>
 * <ul>
 *   <li><b>路径以前端为准</b>：与 {@code oa-web/src/views/_business/contract/contract/api.ts}
 *       的 27 个函数逐条对齐（{@code /invoice/{contractId}}、{@code /task/{id}/status}、
 *       {@code /workOrder/{id}/evaluate}、{@code /change/detail/{id}}、
 *       {@code /settlement/{contractId}/stats}、{@code /paymentRecord/{contractId}} …）。
 *       这一段此前后端完全没有实现，前端五个 Tab 只能挂 mock 数据。</li>
 *   <li><b>与主表控制器同前缀不同类</b>：同挂 {@code /system/contract}，但主表只占
 *       {@code /{id:\d+}} 这一层，子资源都是两层以上路径，Spring 按「精确段数 + 字面量优先」
 *       匹配，不存在抢占；拆开是因为这两块代码的变更原因本就不同。</li>
 *   <li><b>权限串只用库里注册过的</b> {@code oa:contract:query|edit|remove|audit}。
 *       明细行的删除也归 edit（与主表附件删除同口径）：删一行发票不是删一份合同，
 *       挂 remove 会让只有编辑权的经办人在详情页点个删除就 403。
 *       <b>唯一例外</b>是工单回复的两个接口，按需求「任何人都可以一直回复」改挂
 *       {@code @SaCheckLogin}，见 {@code listWorkOrderReplies}。</li>
 *   <li><b>ID 路径一律加数字正则</b>，理由与主表控制器一致。</li>
 *   <li>这里只做绑定与包装：状态合法性、单号生成、派生字段、级联清理全在
 *       {@link SysContractSubAppService}，控制器不写第二遍业务。</li>
 * </ul>
 */
@Validated
@RestController
@RequestMapping("/system/contract")
@RequiredArgsConstructor
public class SysContractSubController {

    private final SysContractSubAppService subService;

    // ==================== 发票 ====================

    /** 某合同的全部发票（开票 + 收票同表，按 type 区分），按开票日期倒序 */
    @SaCheckPermission("oa:contract:query")
    @GetMapping("/invoice/{contractId:\\d+}")
    public R<List<SysContractInvoice>> listInvoices(@PathVariable Long contractId) {
        return R.ok(subService.listInvoices(contractId));
    }

    /** 保存发票：无 id 新增、有 id 整行覆盖 */
    @SaCheckPermission("oa:contract:edit")
    @PostMapping("/invoice")
    public R<Void> saveInvoice(@RequestBody SysContractInvoice invoice) {
        subService.saveInvoice(invoice);
        return R.ok();
    }

    @SaCheckPermission("oa:contract:edit")
    @DeleteMapping("/invoice/{id:\\d+}")
    public R<Void> removeInvoice(@PathVariable Long id) {
        subService.removeInvoice(id);
        return R.ok();
    }

    // ==================== 合同任务 ====================

    /** 某合同的全部任务，每行带 commentCount（一次批量统计，不逐任务 count） */
    @SaCheckPermission("oa:contract:query")
    @GetMapping("/task/{contractId:\\d+}")
    public R<List<SysContractTask>> listTasks(@PathVariable Long contractId) {
        return R.ok(subService.listTasks(contractId));
    }

    @SaCheckPermission("oa:contract:edit")
    @PostMapping("/task")
    public R<Void> saveTask(@RequestBody SysContractTask task) {
        subService.saveTask(task);
        return R.ok();
    }

    /** 删任务连带删评论 */
    @SaCheckPermission("oa:contract:edit")
    @DeleteMapping("/task/{id:\\d+}")
    public R<Void> removeTask(@PathVariable Long id) {
        subService.removeTask(id);
        return R.ok();
    }

    /**
     * 任务状态流转（完成 / 取消 / 重新打开）。
     * 与 {@code POST /task} 分开：整行覆盖会把没进请求体的描述、负责人清成空，
     * 卡片上的快捷按钮必须只动状态列。
     */
    @SaCheckPermission("oa:contract:edit")
    @PutMapping("/task/{id:\\d+}/status")
    public R<Void> changeTaskStatus(@PathVariable Long id, @RequestBody SysContractSubBo.StatusItem body) {
        subService.changeTaskStatus(id, body.getStatus());
        return R.ok();
    }

    /** 某任务的全部评论，按时间正序 */
    @SaCheckPermission("oa:contract:query")
    @GetMapping("/task/{taskId:\\d+}/comment")
    public R<List<SysContractTaskComment>> listTaskComments(@PathVariable Long taskId) {
        return R.ok(subService.listTaskComments(taskId));
    }

    /**
     * 追加评论。taskId 以路径为准，请求体里的同名字段不采信；
     * 评论人取登录态，防止以他人名义在任务下留痕。
     */
    @SaCheckPermission("oa:contract:edit")
    @PostMapping("/task/{taskId:\\d+}/comment")
    public R<Void> addTaskComment(@PathVariable Long taskId, @RequestBody SysContractTaskComment comment) {
        subService.addTaskComment(taskId, comment.getContent());
        return R.ok();
    }

    // ==================== 合同工单 ====================

    /** 某合同的全部工单，出参含 typeName/statusName/priorityName/slaOverdue 派生字段 */
    @SaCheckPermission("oa:contract:query")
    @GetMapping("/workOrder/{contractId:\\d+}")
    public R<List<SysContractWorkOrder>> listWorkOrders(@PathVariable Long contractId) {
        return R.ok(subService.listWorkOrders(contractId));
    }

    @SaCheckPermission("oa:contract:edit")
    @PostMapping("/workOrder")
    public R<Void> saveWorkOrder(@RequestBody SysContractWorkOrder workOrder) {
        subService.saveWorkOrder(workOrder);
        return R.ok();
    }

    @SaCheckPermission("oa:contract:edit")
    @DeleteMapping("/workOrder/{id:\\d+}")
    public R<Void> removeWorkOrder(@PathVariable Long id) {
        subService.removeWorkOrder(id);
        return R.ok();
    }

    /** 满意度评价：只补 score/comment 两列，不改工单状态 */
    @SaCheckPermission("oa:contract:edit")
    @PostMapping("/workOrder/{id:\\d+}/evaluate")
    public R<Void> evaluateWorkOrder(@PathVariable Long id, @RequestBody SysContractSubBo.EvaluateItem body) {
        subService.evaluateWorkOrder(id, body.getScore(), body.getComment());
        return R.ok();
    }

    // ==================== 工单回复（处理进展时间轴） ====================

    /**
     * 某工单的全部回复，按时间正序（最早的在最上面）。
     *
     * <p>20261105-chenweihua：需求是「任何人都可以一直回复工单」，所以这两个接口只验登录
     * （{@code @SaCheckLogin}），不挂 {@code oa:contract:query|edit}——挂了权限码的话，
     * 没有合同编辑权的账号在工单下点提交只会拿到 403，而看回复也得跟着一起被拦。
     * 这是本控制器里唯一两处不用权限码的入口，不是漏写。</p>
     */
    @SaCheckLogin
    @GetMapping("/workOrder/{id:\\d+}/replies")
    public R<List<SysContractWorkOrderReply>> listWorkOrderReplies(@PathVariable Long id) {
        return R.ok(subService.listWorkOrderReplies(id));
    }

    /**
     * 追加一条回复。工单ID以路径为准，请求体只取 content；
     * 回复人与时间由服务端按登录态与自动填充写入，不采信前端传值。
     */
    @SaCheckLogin
    @PostMapping("/workOrder/{id:\\d+}/reply")
    public R<Void> addWorkOrderReply(@PathVariable Long id, @RequestBody SysContractWorkOrderReply reply) {
        subService.addWorkOrderReply(id, reply.getContent());
        return R.ok();
    }

    // ==================== 合同变更 ====================

    @SaCheckPermission("oa:contract:query")
    @GetMapping("/change/{contractId:\\d+}")
    public R<List<SysContractChange>> listChanges(@PathVariable Long contractId) {
        return R.ok(subService.listChanges(contractId));
    }

    /**
     * 变更详情（主行 + diffList）。
     * 路径多一层 detail 而不是 {@code /change/{id}}：后者与列表接口 {@code /change/{contractId}}
     * 同形，一个数字会被当成合同ID，两个入口的语义就分不开了。
     */
    @SaCheckPermission("oa:contract:query")
    @GetMapping("/change/detail/{id:\\d+}")
    public R<SysContractChange> changeDetail(@PathVariable Long id) {
        return R.ok(subService.getChangeDetail(id));
    }

    /**
     * 保存变更申请。差异明细随 diffList 一并提交：null 表示本次没动差异（保留原行），
     * 空数组才是清空差异。
     */
    @SaCheckPermission("oa:contract:edit")
    @PostMapping("/change")
    public R<Void> saveChange(@RequestBody SysContractChange change) {
        subService.saveChange(change, change.getDiffList());
        return R.ok();
    }

    /** 删变更连带删差异行 */
    @SaCheckPermission("oa:contract:edit")
    @DeleteMapping("/change/{id:\\d+}")
    public R<Void> removeChange(@PathVariable Long id) {
        subService.removeChange(id);
        return R.ok();
    }

    /** 提交审批（草稿 -> 待审） */
    @SaCheckPermission("oa:contract:edit")
    @PostMapping("/change/{id:\\d+}/submit")
    public R<Void> submitChange(@PathVariable Long id) {
        subService.submitChange(id);
        return R.ok();
    }

    /** 审批变更：只改变更单状态，合同金额须另行编辑 */
    @SaCheckPermission("oa:contract:audit")
    @PostMapping("/change/{id:\\d+}/approve")
    public R<Void> approveChange(@PathVariable Long id, @RequestBody SysContractSubBo.ApproveItem body) {
        if (body.getApproved() == null) {
            throw new ServiceException("请选择审批结论");
        }
        subService.approveChange(id, body.getApproved(), body.getComment());
        return R.ok();
    }

    // ==================== 合同结算 ====================

    @SaCheckPermission("oa:contract:query")
    @GetMapping("/settlement/{contractId:\\d+}")
    public R<List<SysContractSettlement>> listSettlements(@PathVariable Long contractId) {
        return R.ok(subService.listSettlements(contractId));
    }

    /** 结算统计四数：合同金额 / 已结算 / 待结算 / 未结算 */
    @SaCheckPermission("oa:contract:query")
    @GetMapping("/settlement/{contractId:\\d+}/stats")
    public R<SysContractSubAppService.SettlementStats> settlementStats(@PathVariable Long contractId) {
        return R.ok(subService.settlementStats(contractId));
    }

    @SaCheckPermission("oa:contract:edit")
    @PostMapping("/settlement")
    public R<Void> saveSettlement(@RequestBody SysContractSettlement settlement) {
        subService.saveSettlement(settlement);
        return R.ok();
    }

    @SaCheckPermission("oa:contract:edit")
    @DeleteMapping("/settlement/{id:\\d+}")
    public R<Void> removeSettlement(@PathVariable Long id) {
        subService.removeSettlement(id);
        return R.ok();
    }

    /** 提交结算（草稿 -> 待审） */
    @SaCheckPermission("oa:contract:edit")
    @PostMapping("/settlement/{id:\\d+}/submit")
    public R<Void> submitSettlement(@PathVariable Long id) {
        subService.submitSettlement(id);
        return R.ok();
    }

    // ==================== 收付款记录 ====================

    @SaCheckPermission("oa:contract:query")
    @GetMapping("/paymentRecord/{contractId:\\d+}")
    public R<List<SysContractPaymentRecord>> listPaymentRecords(@PathVariable Long contractId) {
        return R.ok(subService.listPaymentRecords(contractId));
    }

    @SaCheckPermission("oa:contract:edit")
    @PostMapping("/paymentRecord")
    public R<Void> savePaymentRecord(@RequestBody SysContractPaymentRecord record) {
        subService.savePaymentRecord(record);
        return R.ok();
    }

    @SaCheckPermission("oa:contract:edit")
    @DeleteMapping("/paymentRecord/{id:\\d+}")
    public R<Void> removePaymentRecord(@PathVariable Long id) {
        subService.removePaymentRecord(id);
        return R.ok();
    }
}
