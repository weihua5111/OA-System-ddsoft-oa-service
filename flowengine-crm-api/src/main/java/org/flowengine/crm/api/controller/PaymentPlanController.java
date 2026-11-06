package org.flowengine.crm.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.crm.api.vo.PageResultVO;
import org.flowengine.crm.application.cmd.PaymentPlanCmd;
import org.flowengine.crm.application.service.PaymentPlanApplicationService;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmPaymentPlan;
import org.flowengine.crm.domain.query.PaymentPlanQuery;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * CRM 回款计划接口。
 * 20261026-chenweihua：Controller 只做参数接收 → 转发 → 组装返回，不写业务规则（规范 §1.1）。
 */
@Slf4j
/**
 * 20261026-chenweihua：显式 Bean 名，CRM 模块统一 crm 前缀。
 * Spring 默认取「首字母小写的类名」当 Bean 名，与其它模块同名类会直接抢名导致启动失败。
 */
@RestController("crmPaymentPlanController")
@RequestMapping("/crm/payment-plan")
@RequiredArgsConstructor
public class PaymentPlanController {

    private final PaymentPlanApplicationService paymentPlanService;

    /** 回款计划分页列表 */
    @SaCheckPermission("crm:payment-plan:list")
    @GetMapping("/page")
    public R<PageResultVO<FeCrmPaymentPlan>> page(@RequestParam(defaultValue = "1") int pageNum,
                                                  @RequestParam(defaultValue = "10") int pageSize,
                                                  PaymentPlanQuery query) {
        PageResult<FeCrmPaymentPlan> result = paymentPlanService.page(pageNum, pageSize, query);
        return R.ok(PageResultVO.of(result.getRows(), result.getTotal(), result.getPageNum(), result.getPageSize()));
    }

    /** 回款计划列表（下拉选择用） */
    @SaCheckPermission("crm:payment-plan:list")
    @GetMapping("/list")
    public R<List<FeCrmPaymentPlan>> list(PaymentPlanQuery query) {
        return R.ok(paymentPlanService.list(query));
    }

    /**
     * 逾期计划：计划日期已过且仍是待回款/部分回款。
     * 20261106-chenweihua（审计 B5）：接同一份可选筛选条件（scope/ownerId/deptId），
     * 视图之间不能一个收敛一个不收敛 —— 契约 §2.2 要求所有列表接口都接受 scope。
     */
    @SaCheckPermission("crm:payment-plan:list")
    @GetMapping("/overdue")
    public R<List<FeCrmPaymentPlan>> overdue(PaymentPlanQuery query) {
        return R.ok(paymentPlanService.overdue(query));
    }

    /** 回款计划详情 */
    @SaCheckPermission("crm:payment-plan:query")
    @GetMapping("/{id}")
    public R<FeCrmPaymentPlan> detail(@PathVariable Long id) {
        return R.ok(paymentPlanService.detail(id));
    }

    /** 新建回款计划 */
    @SaCheckPermission("crm:payment-plan:add")
    @PostMapping
    public R<String> create(@RequestBody PaymentPlanCmd cmd) {
        // 必须用 R.ok("操作成功", String.valueOf(id))：R.ok(String msg) 重载会把 ID 塞进 msg、data 仍是 null
        return R.ok("操作成功", String.valueOf(paymentPlanService.create(cmd)));
    }

    /** 修改回款计划 */
    @SaCheckPermission("crm:payment-plan:edit")
    @PostMapping("/update")
    public R<Void> update(@RequestBody PaymentPlanCmd cmd) {
        paymentPlanService.update(cmd);
        return R.ok();
    }

    /** 删除回款计划 */
    @SaCheckPermission("crm:payment-plan:remove")
    @PostMapping("/{id}/remove")
    public R<Void> remove(@PathVariable Long id) {
        paymentPlanService.remove(id);
        return R.ok();
    }
}
