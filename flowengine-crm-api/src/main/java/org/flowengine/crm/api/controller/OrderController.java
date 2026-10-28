package org.flowengine.crm.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.crm.api.vo.PageResultVO;
import org.flowengine.crm.application.cmd.ApprovalActionCmd;
import org.flowengine.crm.application.cmd.OrderCmd;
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
}
