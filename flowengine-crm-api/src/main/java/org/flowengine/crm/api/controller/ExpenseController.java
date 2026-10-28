package org.flowengine.crm.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.crm.api.vo.PageResultVO;
import org.flowengine.crm.application.cmd.ExpenseCmd;
import org.flowengine.crm.application.cmd.ExpenseReimburseCmd;
import org.flowengine.crm.application.service.ExpenseApplicationService;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmExpense;
import org.flowengine.crm.domain.query.ExpenseQuery;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * CRM 费用接口。
 * 20261026-chenweihua：Controller 只做参数接收 → 转发 → 组装返回，不写业务规则（规范 §1.1）。
 */
@Slf4j
/**
 * 20261026-chenweihua：显式 Bean 名，CRM 模块统一 crm 前缀。
 * Spring 默认取「首字母小写的类名」当 Bean 名，与其它模块同名类会直接抢名导致启动失败。
 */
@RestController("crmExpenseController")
@RequestMapping("/crm/expense")
@RequiredArgsConstructor
public class ExpenseController {

    private final ExpenseApplicationService expenseService;

    /** 费用分页列表 */
    @SaCheckPermission("crm:expense:list")
    @GetMapping("/page")
    public R<PageResultVO<FeCrmExpense>> page(@RequestParam(defaultValue = "1") int pageNum,
                                               @RequestParam(defaultValue = "10") int pageSize,
                                               ExpenseQuery query) {
        PageResult<FeCrmExpense> result = expenseService.page(pageNum, pageSize, query);
        return R.ok(PageResultVO.of(result.getRows(), result.getTotal(), result.getPageNum(), result.getPageSize()));
    }

    /** 费用列表（下拉选择用） */
    @SaCheckPermission("crm:expense:list")
    @GetMapping("/list")
    public R<List<FeCrmExpense>> list(ExpenseQuery query) {
        return R.ok(expenseService.list(query));
    }

    /** 费用详情 */
    @SaCheckPermission("crm:expense:query")
    @GetMapping("/{id}")
    public R<FeCrmExpense> detail(@PathVariable Long id) {
        return R.ok(expenseService.detail(id));
    }

    /** 新建费用 */
    @SaCheckPermission("crm:expense:add")
    @PostMapping
    public R<String> create(@RequestBody ExpenseCmd cmd) {
        // 必须用 R.ok("操作成功", String.valueOf(id))：R.ok(String msg) 重载会把 ID 塞进 msg、data 仍是 null
        return R.ok("操作成功", String.valueOf(expenseService.create(cmd)));
    }

    /** 修改费用 */
    @SaCheckPermission("crm:expense:edit")
    @PostMapping("/update")
    public R<Void> update(@RequestBody ExpenseCmd cmd) {
        expenseService.update(cmd);
        return R.ok();
    }

    /** 删除费用 */
    @SaCheckPermission("crm:expense:remove")
    @PostMapping("/{id}/remove")
    public R<Void> remove(@PathVariable Long id) {
        expenseService.remove(id);
        return R.ok();
    }

    /** 关联报销单：把费用挂到指定报销单上 */
    @SaCheckPermission("crm:expense:edit")
    @PostMapping("/{id}/reimburse")
    public R<Void> reimburse(@PathVariable Long id, @RequestBody ExpenseReimburseCmd cmd) {
        expenseService.reimburse(id, cmd);
        return R.ok();
    }
}
