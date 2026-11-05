package org.flowengine.crm.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.crm.api.vo.CrmDocDetailVO;
import org.flowengine.crm.api.vo.PageResultVO;
import org.flowengine.crm.application.cmd.ApprovalActionCmd;
import org.flowengine.crm.application.cmd.ApprovalTransferCmd;
import org.flowengine.crm.application.cmd.CrmTopCmd;
import org.flowengine.crm.application.cmd.OrderCmd;
import org.flowengine.crm.application.cmd.OrderTransferCmd;
import org.flowengine.crm.application.service.OrderApplicationService;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmOrder;
import org.flowengine.crm.domain.query.OrderQuery;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 订单接口。
 * 20261026-chenweihua：Controller 只做参数接收 → 转发 → 组装返回，不写业务规则（规范 R5）。
 */
@Slf4j
@RestController("crmOrderController")
@RequestMapping("/crm/order")
@RequiredArgsConstructor
public class OrderController {

    private final OrderApplicationService orderService;

    /** 订单分页列表 */
    @SaCheckPermission("crm:order:list")
    @GetMapping("/page")
    public R<PageResultVO<FeCrmOrder>> page(@RequestParam(defaultValue = "1") int pageNum,
                                             @RequestParam(defaultValue = "10") int pageSize,
                                             OrderQuery query) {
        PageResult<FeCrmOrder> result = orderService.page(pageNum, pageSize, query);
        return R.ok(PageResultVO.of(result.getRows(), result.getTotal(), result.getPageNum(), result.getPageSize()));
    }

    /** 订单列表（下拉选择用） */
    @SaCheckPermission("crm:order:list")
    @GetMapping("/list")
    public R<List<FeCrmOrder>> list(OrderQuery query) {
        return R.ok(orderService.list(query));
    }

    /** 订单详情 */
    @SaCheckPermission("crm:order:query")
    @GetMapping("/{id}")
    public R<FeCrmOrder> detail(@PathVariable Long id) {
        return R.ok(orderService.detail(id));
    }

    /**
     * 单据详情（BP-04）：单据主体 + 当前状态 + 可执行动作 + 审批轨迹。
     *
     * <p>20261104-chenweihua：与上面那个 {@code GET /{id}} 的区别是它多给了两样东西 ——
     * <b>当前状态下服务端放行的动作码</b>（前端据此渲染按钮）与<b>审批轨迹</b>
     * （订单动态区的数据源）。前者让「状态 → 动作」的判定从前端搬到服务端，
     * 后者让动态区不再靠前端硬拼两条。
     */
    @SaCheckPermission("crm:order:query")
    @GetMapping("/{id}/detail")
    public R<CrmDocDetailVO> docDetail(@PathVariable Long id) {
        return R.ok(orderService.docDetail(id));
    }

    /** 新建订单 */
    @SaCheckPermission("crm:order:add")
    @PostMapping
    public R<String> create(@RequestBody OrderCmd cmd) {
        // 必须用 R.ok("操作成功", String.valueOf(id))，不能 R.ok(String.valueOf(id))：
        // 后者会命中 R.ok(String msg) 重载，把 ID 塞进 msg、data 仍是 null。
        return R.ok("操作成功", String.valueOf(orderService.create(cmd)));
    }

    /** 修改订单 */
    @SaCheckPermission("crm:order:edit")
    @PostMapping("/update")
    public R<Void> update(@RequestBody OrderCmd cmd) {
        orderService.update(cmd);
        return R.ok();
    }

    /** 删除订单 */
    @SaCheckPermission("crm:order:remove")
    @PostMapping("/{id}/remove")
    public R<Void> remove(@PathVariable Long id) {
        orderService.remove(id);
        return R.ok();
    }

    /** 提交审批，返回新建的审批单 id */
    @SaCheckPermission("crm:order:submit")
    @PostMapping("/{id}/submit")
    public R<String> submit(@PathVariable Long id) {
        return R.ok("操作成功", String.valueOf(orderService.submit(id)));
    }

    /** 审批订单 */
    @SaCheckPermission("crm:order:approve")
    @PostMapping("/{id}/approve")
    public R<Void> approve(@PathVariable Long id, @RequestBody ApprovalActionCmd cmd) {
        orderService.approve(id, cmd);
        return R.ok();
    }

    /**
     * 转他人审批（BP-04）。
     *
     * <p>20261104-chenweihua：原型的阶段条有「1级审批 / 2级审批」两段，
     * 1 级审批人可以把单子转给 2 级审批人 —— 此前后端没有这条路径，
     * 页面上「转他人审批」按钮一直是置灰的。
     */
    @SaCheckPermission("crm:order:approve")
    @PostMapping("/{id}/transfer-approval")
    public R<Void> transferApproval(@PathVariable Long id, @RequestBody ApprovalTransferCmd cmd) {
        orderService.transferApproval(id, cmd);
        return R.ok();
    }

    /**
     * 转移订单。
     * 20261030-chenweihua（BP-09）：单独一个端点，不复用 update ——
     * 转移要留痕（变更流水）、要按勾选连带转移关联记录，
     * 混进 update 里就会变成「改一下负责人算不算转移」这种说不清的行为。
     */
    @SaCheckPermission("crm:order:transfer")
    @PostMapping("/{id}/transfer")
    public R<Void> transfer(@PathVariable Long id, @RequestBody OrderTransferCmd cmd) {
        orderService.transfer(id, cmd);
        return R.ok();
    }

    /**
     * 置顶 / 取消置顶（BP-14）。
     *
     * <p>20261105-chenweihua：权限位与「编辑资料」同一位（置顶只是列表位置的快捷标记），
     * 数据范围由应用层按各域规则校验。
     */
    @SaCheckPermission("crm:order:edit")
    @PostMapping("/top")
    public R<Integer> setTop(@RequestBody CrmTopCmd cmd) {
        return R.ok(orderService.setTop(cmd.getIds(), cmd.getTop()));
    }

}
