package org.flowengine.crm.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.crm.api.vo.CrmDocDetailVO;
import org.flowengine.crm.api.vo.PageResultVO;
import org.flowengine.crm.application.cmd.CrmTopCmd;
import org.flowengine.crm.application.cmd.FinanceApproveCmd;
import org.flowengine.crm.application.cmd.PaymentCmd;
import org.flowengine.crm.application.service.PaymentApplicationService;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmPayment;
import org.flowengine.crm.domain.query.PaymentQuery;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * CRM 回款单接口。
 * 20261026-chenweihua：Controller 只做参数接收 → 转发 → 组装返回，不写业务规则（规范 §1.1）。
 */
@Slf4j
/**
 * 20261026-chenweihua：显式 Bean 名，CRM 模块统一 crm 前缀。
 * Spring 默认取「首字母小写的类名」当 Bean 名，与其它模块同名类会直接抢名导致启动失败。
 */
@RestController("crmPaymentController")
@RequestMapping("/crm/payment")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentApplicationService paymentService;

    /** 回款单分页列表 */
    @SaCheckPermission("crm:payment:list")
    @GetMapping("/page")
    public R<PageResultVO<FeCrmPayment>> page(@RequestParam(defaultValue = "1") int pageNum,
                                               @RequestParam(defaultValue = "10") int pageSize,
                                               PaymentQuery query) {
        PageResult<FeCrmPayment> result = paymentService.page(pageNum, pageSize, query);
        return R.ok(PageResultVO.of(result.getRows(), result.getTotal(), result.getPageNum(), result.getPageSize()));
    }

    /** 回款单列表（下拉选择用） */
    @SaCheckPermission("crm:payment:list")
    @GetMapping("/list")
    public R<List<FeCrmPayment>> list(PaymentQuery query) {
        return R.ok(paymentService.list(query));
    }

    /** 回款单详情 */
    @SaCheckPermission("crm:payment:query")
    @GetMapping("/{id}")
    public R<FeCrmPayment> detail(@PathVariable Long id) {
        return R.ok(paymentService.detail(id));
    }

    /**
     * 单据详情（BP-04）：单据主体 + 当前状态 + 可执行动作 + 审批轨迹。
     */
    @SaCheckPermission("crm:payment:query")
    @GetMapping("/{id}/detail")
    public R<CrmDocDetailVO> docDetail(@PathVariable Long id) {
        return R.ok(paymentService.docDetail(id));
    }

    /** 新建回款单 */
    @SaCheckPermission("crm:payment:add")
    @PostMapping
    public R<String> create(@RequestBody PaymentCmd cmd) {
        // 必须用 R.ok("操作成功", String.valueOf(id))：R.ok(String msg) 重载会把 ID 塞进 msg、data 仍是 null
        return R.ok("操作成功", String.valueOf(paymentService.create(cmd)));
    }

    /** 修改回款单 */
    @SaCheckPermission("crm:payment:edit")
    @PostMapping("/update")
    public R<Void> update(@RequestBody PaymentCmd cmd) {
        paymentService.update(cmd);
        return R.ok();
    }

    /** 删除回款单 */
    @SaCheckPermission("crm:payment:remove")
    @PostMapping("/{id}/remove")
    public R<Void> remove(@PathVariable Long id) {
        paymentService.remove(id);
        return R.ok();
    }

    /** 提交审批：新建审批单并把回款单置为审批中 */
    @SaCheckPermission("crm:payment:submit")
    @PostMapping("/{id}/submit")
    public R<Void> submit(@PathVariable Long id) {
        paymentService.submit(id);
        return R.ok();
    }

    /** 审批：单据与审批单状态同步，通过时把金额记入回款计划 */
    @SaCheckPermission("crm:payment:approve")
    @PostMapping("/{id}/approve")
    public R<Void> approve(@PathVariable Long id, @RequestBody FinanceApproveCmd cmd) {
        paymentService.approve(id, cmd);
        return R.ok();
    }

    /**
     * 置顶 / 取消置顶（BP-14）。
     *
     * <p>20261105-chenweihua：权限位与「编辑资料」同一位（置顶只是列表位置的快捷标记），
     * 数据范围由应用层按各域规则校验。
     */
    @SaCheckPermission("crm:payment:edit")
    @PostMapping("/top")
    public R<Integer> setTop(@RequestBody CrmTopCmd cmd) {
        return R.ok(paymentService.setTop(cmd.getIds(), cmd.getTop()));
    }

}
