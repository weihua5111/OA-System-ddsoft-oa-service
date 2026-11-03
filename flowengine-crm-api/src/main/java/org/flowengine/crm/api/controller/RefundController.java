package org.flowengine.crm.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.crm.api.vo.CrmDocDetailVO;
import org.flowengine.crm.api.vo.PageResultVO;
import org.flowengine.crm.application.cmd.FinanceApproveCmd;
import org.flowengine.crm.application.cmd.RefundCmd;
import org.flowengine.crm.application.service.RefundApplicationService;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmRefund;
import org.flowengine.crm.domain.query.RefundQuery;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * CRM 退款单接口。
 * 20261026-chenweihua：Controller 只做参数接收 → 转发 → 组装返回，不写业务规则（规范 §1.1）。
 */
@Slf4j
/**
 * 20261026-chenweihua：显式 Bean 名，CRM 模块统一 crm 前缀。
 * Spring 默认取「首字母小写的类名」当 Bean 名，与其它模块同名类会直接抢名导致启动失败。
 */
@RestController("crmRefundController")
@RequestMapping("/crm/refund")
@RequiredArgsConstructor
public class RefundController {

    private final RefundApplicationService refundService;

    /** 退款单分页列表 */
    @SaCheckPermission("crm:refund:list")
    @GetMapping("/page")
    public R<PageResultVO<FeCrmRefund>> page(@RequestParam(defaultValue = "1") int pageNum,
                                              @RequestParam(defaultValue = "10") int pageSize,
                                              RefundQuery query) {
        PageResult<FeCrmRefund> result = refundService.page(pageNum, pageSize, query);
        return R.ok(PageResultVO.of(result.getRows(), result.getTotal(), result.getPageNum(), result.getPageSize()));
    }

    /** 退款单列表（下拉选择用） */
    @SaCheckPermission("crm:refund:list")
    @GetMapping("/list")
    public R<List<FeCrmRefund>> list(RefundQuery query) {
        return R.ok(refundService.list(query));
    }

    /** 退款单详情 */
    @SaCheckPermission("crm:refund:query")
    @GetMapping("/{id}")
    public R<FeCrmRefund> detail(@PathVariable Long id) {
        return R.ok(refundService.detail(id));
    }

    /**
     * 单据详情（BP-04）：单据主体 + 当前状态 + 可执行动作 + 审批轨迹。
     */
    @SaCheckPermission("crm:refund:query")
    @GetMapping("/{id}/detail")
    public R<CrmDocDetailVO> docDetail(@PathVariable Long id) {
        return R.ok(refundService.docDetail(id));
    }

    /** 新建退款单 */
    @SaCheckPermission("crm:refund:add")
    @PostMapping
    public R<String> create(@RequestBody RefundCmd cmd) {
        // 必须用 R.ok("操作成功", String.valueOf(id))：R.ok(String msg) 重载会把 ID 塞进 msg、data 仍是 null
        return R.ok("操作成功", String.valueOf(refundService.create(cmd)));
    }

    /** 修改退款单 */
    @SaCheckPermission("crm:refund:edit")
    @PostMapping("/update")
    public R<Void> update(@RequestBody RefundCmd cmd) {
        refundService.update(cmd);
        return R.ok();
    }

    /** 删除退款单 */
    @SaCheckPermission("crm:refund:remove")
    @PostMapping("/{id}/remove")
    public R<Void> remove(@PathVariable Long id) {
        refundService.remove(id);
        return R.ok();
    }

    /** 提交审批：新建审批单并把退款单置为审批中 */
    @SaCheckPermission("crm:refund:submit")
    @PostMapping("/{id}/submit")
    public R<Void> submit(@PathVariable Long id) {
        refundService.submit(id);
        return R.ok();
    }

    /** 审批：单据与审批单状态同步 */
    @SaCheckPermission("crm:refund:approve")
    @PostMapping("/{id}/approve")
    public R<Void> approve(@PathVariable Long id, @RequestBody FinanceApproveCmd cmd) {
        refundService.approve(id, cmd);
        return R.ok();
    }
}
