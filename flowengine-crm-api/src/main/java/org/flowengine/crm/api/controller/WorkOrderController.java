package org.flowengine.crm.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.crm.api.vo.CrmDocDetailVO;
import org.flowengine.crm.api.vo.PageResultVO;
import org.flowengine.crm.application.cmd.WorkOrderCmd;
import org.flowengine.crm.application.cmd.WorkOrderFinishCmd;
import org.flowengine.crm.application.cmd.WorkOrderReturnCmd;
import org.flowengine.crm.application.cmd.WorkOrderTransferCmd;
import org.flowengine.crm.application.service.WorkOrderApplicationService;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmWorkOrder;
import org.flowengine.crm.domain.query.WorkOrderQuery;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 工单接口（契约 §4.5）。
 * 20261026-chenweihua：Controller 只做参数接收 → 转发 → 组装返回，不写业务规则（规范 §1.1）。
 *
 * <p>20261026-chenweihua：显式指定 bean 名 —— 项目里已存在同名 TaskController，
 * 用默认 bean 名会在同一 Spring 上下文里撞名导致启动失败。
 */
@Slf4j
@RestController("crmWorkOrderController")
@RequestMapping("/crm/work-order")
@RequiredArgsConstructor
public class WorkOrderController {

    private final WorkOrderApplicationService workOrderService;

    /** 工单分页列表 */
    @SaCheckPermission("crm:work-order:list")
    @GetMapping("/page")
    public R<PageResultVO<FeCrmWorkOrder>> page(@RequestParam(defaultValue = "1") int pageNum,
                                                @RequestParam(defaultValue = "10") int pageSize,
                                                WorkOrderQuery query) {
        PageResult<FeCrmWorkOrder> result = workOrderService.page(pageNum, pageSize, query);
        return R.ok(PageResultVO.of(result.getRows(), result.getTotal(), result.getPageNum(), result.getPageSize()));
    }

    /** 工单列表（下拉选择用） */
    @SaCheckPermission("crm:work-order:list")
    @GetMapping("/list")
    public R<List<FeCrmWorkOrder>> list(WorkOrderQuery query) {
        return R.ok(workOrderService.list(query));
    }

    /** 工单详情 */
    @SaCheckPermission("crm:work-order:query")
    @GetMapping("/{id}")
    public R<FeCrmWorkOrder> detail(@PathVariable Long id) {
        return R.ok(workOrderService.detail(id));
    }

    /**
     * 单据详情（BP-04）：工单主体 + 当前状态 + 可执行动作 + 操作轨迹。
     *
     * <p>20261104-chenweihua：工单没有审批单，轨迹段是操作流水（完结 / 退回 / 转办）。
     */
    @SaCheckPermission("crm:work-order:query")
    @GetMapping("/{id}/detail")
    public R<CrmDocDetailVO> docDetail(@PathVariable Long id) {
        return R.ok(workOrderService.docDetail(id));
    }

    /** 新建工单 */
    @SaCheckPermission("crm:work-order:add")
    @PostMapping
    public R<String> create(@RequestBody WorkOrderCmd cmd) {
        // 必须用 R.ok("操作成功", String.valueOf(id))，不能 R.ok(String.valueOf(id))：
        // 后者会命中 R.ok(String msg) 重载，把 ID 塞进 msg、data 仍是 null。
        return R.ok("操作成功", String.valueOf(workOrderService.create(cmd)));
    }

    /** 修改工单 */
    @SaCheckPermission("crm:work-order:edit")
    @PostMapping("/update")
    public R<Void> update(@RequestBody WorkOrderCmd cmd) {
        workOrderService.update(cmd);
        return R.ok();
    }

    /** 完结工单 */
    @SaCheckPermission("crm:work-order:edit")
    @PostMapping("/{id}/finish")
    public R<Void> finish(@PathVariable Long id, @RequestBody WorkOrderFinishCmd cmd) {
        workOrderService.finish(id, cmd);
        return R.ok();
    }

    /** 退回工单 */
    @SaCheckPermission("crm:work-order:edit")
    @PostMapping("/{id}/return")
    public R<Void> returnOrder(@PathVariable Long id, @RequestBody WorkOrderReturnCmd cmd) {
        workOrderService.returnOrder(id, cmd);
        return R.ok();
    }

    /** 转他人处理 */
    @SaCheckPermission("crm:work-order:edit")
    @PostMapping("/{id}/transfer")
    public R<Void> transfer(@PathVariable Long id, @RequestBody WorkOrderTransferCmd cmd) {
        workOrderService.transfer(id, cmd);
        return R.ok();
    }

    /** 删除工单 */
    @SaCheckPermission("crm:work-order:remove")
    @PostMapping("/{id}/remove")
    public R<Void> remove(@PathVariable Long id) {
        workOrderService.remove(id);
        return R.ok();
    }
}
