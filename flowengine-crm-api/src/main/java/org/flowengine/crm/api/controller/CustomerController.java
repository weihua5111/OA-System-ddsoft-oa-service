package org.flowengine.crm.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.crm.api.vo.PageResultVO;
import org.flowengine.crm.application.cmd.CrmTopCmd;
import org.flowengine.crm.application.cmd.CustomerBatchCmd;
import org.flowengine.crm.application.cmd.CustomerCmd;
import org.flowengine.crm.application.cmd.CustomerKeyCmd;
import org.flowengine.crm.application.cmd.CustomerMergeCmd;
import org.flowengine.crm.application.cmd.CustomerToPublicCmd;
import org.flowengine.crm.application.cmd.CustomerTransferCmd;
import org.flowengine.crm.application.service.CustomerApplicationService;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmBizChangeLog;
import org.flowengine.crm.domain.entity.FeCrmCustomer;
import org.flowengine.crm.domain.entity.FeCrmCustomerOwnership;
import org.flowengine.crm.domain.query.CustomerQuery;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 客户接口（契约 §4.1）。
 * 20261026-chenweihua：Controller 只做参数接收 → 转发 → 组装返回，不写业务规则（规范 §1.1）。
 *
 * <p>20261026-chenweihua：显式指定 bean 名 —— 项目里已存在同名 ContactController，
 * 用默认 bean 名会在同一 Spring 上下文里撞名导致启动失败。
 */
@Slf4j
@RestController("crmCustomerController")
@RequestMapping("/crm/customer")
@RequiredArgsConstructor
public class CustomerController {

    private final CustomerApplicationService customerService;

    /** 客户分页列表 */
    @SaCheckPermission("crm:customer:list")
    @GetMapping("/page")
    public R<PageResultVO<FeCrmCustomer>> page(@RequestParam(defaultValue = "1") int pageNum,
                                                @RequestParam(defaultValue = "10") int pageSize,
                                                CustomerQuery query) {
        PageResult<FeCrmCustomer> result = customerService.page(pageNum, pageSize, query);
        return R.ok(PageResultVO.of(result.getRows(), result.getTotal(), result.getPageNum(), result.getPageSize()));
    }

    /** 客户列表（下拉选择用） */
    @SaCheckPermission("crm:customer:list")
    @GetMapping("/list")
    public R<List<FeCrmCustomer>> list(CustomerQuery query) {
        return R.ok(customerService.list(query));
    }

    /** 客户详情 */
    @SaCheckPermission("crm:customer:query")
    @GetMapping("/{id}")
    public R<FeCrmCustomer> detail(@PathVariable Long id) {
        return R.ok(customerService.detail(id));
    }

    /** 新增客户 */
    @SaCheckPermission("crm:customer:add")
    @PostMapping
    public R<String> create(@RequestBody CustomerCmd cmd) {
        // 必须用 R.ok("操作成功", String.valueOf(id))，不能用 R.ok(String.valueOf(id))：
        // 后者会命中 R.ok(String msg) 重载，把 ID 塞进 msg、data 仍是 null。
        return R.ok("操作成功", String.valueOf(customerService.create(cmd)));
    }

    /** 修改客户资料 */
    @SaCheckPermission("crm:customer:edit")
    @PostMapping("/update")
    public R<Void> update(@RequestBody CustomerCmd cmd) {
        customerService.update(cmd);
        return R.ok();
    }

    /** 删除客户 */
    @SaCheckPermission("crm:customer:remove")
    @PostMapping("/{id}/remove")
    public R<Void> remove(@PathVariable Long id) {
        customerService.remove(id);
        return R.ok();
    }

    /** 转移客户归属 */
    @SaCheckPermission("crm:customer:transfer")
    @PostMapping("/{id}/transfer")
    public R<Void> transfer(@PathVariable Long id, @RequestBody CustomerTransferCmd cmd) {
        customerService.transfer(id, cmd);
        return R.ok();
    }

    /** 移入公海 */
    @SaCheckPermission("crm:customer:transfer")
    @PostMapping("/{id}/to-public")
    public R<Void> toPublic(@PathVariable Long id, @RequestBody CustomerToPublicCmd cmd) {
        customerService.toPublic(id, cmd);
        return R.ok();
    }

    /** 从公海领取客户 */
    @SaCheckPermission("crm:customer:claim")
    @PostMapping("/{id}/claim")
    public R<Void> claim(@PathVariable Long id) {
        customerService.claim(id);
        return R.ok();
    }

    /** 设为重点客户 */
    @SaCheckPermission("crm:customer:edit")
    @PostMapping("/{id}/key")
    public R<Void> setKey(@PathVariable Long id, @RequestBody CustomerKeyCmd cmd) {
        customerService.setKey(id, cmd);
        return R.ok();
    }

    /** 合并客户 */
    @SaCheckPermission("crm:customer:merge")
    @PostMapping("/merge")
    public R<Void> merge(@RequestBody CustomerMergeCmd cmd) {
        customerService.merge(cmd);
        return R.ok();
    }

    /** 批量编辑客户 */
    @SaCheckPermission("crm:customer:edit")
    @PostMapping("/batch")
    public R<Void> batch(@RequestBody CustomerBatchCmd cmd) {
        customerService.batchUpdate(cmd);
        return R.ok();
    }

    /**
     * 客户归属记录（BP-10）。
     *
     * <p>原型《客户详情》的「归属记录」页签用这个接口。
     * 权限沿用 {@code crm:customer:query} —— 能看客户详情就能看它的归属历史。
     *
     * @param id        客户主键
     * @param pageNum   页码
     * @param pageSize  每页条数
     * @param timeStart 操作时间下界（含，yyyy-MM-dd HH:mm:ss），可空
     * @param timeEnd   操作时间上界（含，yyyy-MM-dd HH:mm:ss），可空
     */
    @SaCheckPermission("crm:customer:query")
    @GetMapping("/{id}/ownership")
    public R<PageResultVO<FeCrmCustomerOwnership>> ownership(
            @PathVariable Long id,
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "10") int pageSize,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime timeStart,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime timeEnd) {
        PageResult<FeCrmCustomerOwnership> result =
                customerService.ownership(id, pageNum, pageSize, timeStart, timeEnd);
        return R.ok(PageResultVO.of(result.getRows(), result.getTotal(), result.getPageNum(), result.getPageSize()));
    }

    /**
     * 客户操作日志（BP-10）。
     *
     * <p>原型《客户详情》的「操作日志」页签用这个接口。
     * 权限沿用 {@code crm:customer:query}。
     *
     * @param id        客户主键
     * @param pageNum   页码
     * @param pageSize  每页条数
     * @param timeStart 变更时间下界（含，yyyy-MM-dd HH:mm:ss），可空
     * @param timeEnd   变更时间上界（含，yyyy-MM-dd HH:mm:ss），可空
     */
    @SaCheckPermission("crm:customer:query")
    @GetMapping("/{id}/changes")
    public R<PageResultVO<FeCrmBizChangeLog>> changes(
            @PathVariable Long id,
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "10") int pageSize,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime timeStart,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime timeEnd) {
        PageResult<FeCrmBizChangeLog> result =
                customerService.changes(id, pageNum, pageSize, timeStart, timeEnd);
        return R.ok(PageResultVO.of(result.getRows(), result.getTotal(), result.getPageNum(), result.getPageSize()));
    }

    /**
     * 移入垃圾客户池（BP-10）。
     *
     * <p>原型《客户流转与保护核心模型》「删除（删除至垃圾客户池）」。
     * 权限沿用 {@code crm:customer:transfer} —— 改归属的动作权限与转交一致。
     */
    @SaCheckPermission("crm:customer:transfer")
    @PostMapping("/{id}/trash")
    public R<Void> trash(@PathVariable Long id, @RequestBody(required = false) CustomerToPublicCmd cmd) {
        customerService.trash(id, cmd);
        return R.ok();
    }

    /**
     * 置顶 / 取消置顶（BP-14）。
     *
     * <p>20261105-chenweihua：权限位与「编辑资料」同一位（置顶只是列表位置的快捷标记），
     * 数据范围由应用层按各域规则校验。
     */
    @SaCheckPermission("crm:customer:edit")
    @PostMapping("/top")
    public R<Integer> setTop(@RequestBody CrmTopCmd cmd) {
        return R.ok(customerService.setTop(cmd.getIds(), cmd.getTop()));
    }

}
