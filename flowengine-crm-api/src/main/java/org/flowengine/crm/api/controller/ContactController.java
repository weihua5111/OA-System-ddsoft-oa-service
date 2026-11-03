package org.flowengine.crm.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.crm.api.vo.PageResultVO;
import org.flowengine.crm.application.cmd.ContactCmd;
import org.flowengine.crm.application.service.ContactApplicationService;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmBizChangeLog;
import org.flowengine.crm.domain.entity.FeCrmContact;
import org.flowengine.crm.domain.query.ContactQuery;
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
 * 联系人接口（契约 §4.2）。
 * 20261026-chenweihua：Controller 只做参数接收 → 转发 → 组装返回，不写业务规则（规范 §1.1）。
 *
 * <p>20261026-chenweihua：显式指定 bean 名 —— 项目里已存在同名 ContactController，
 * 用默认 bean 名会在同一 Spring 上下文里撞名导致启动失败。
 */
@Slf4j
@RestController("crmContactController")
@RequestMapping("/crm/contact")
@RequiredArgsConstructor
public class ContactController {

    private final ContactApplicationService contactService;

    /** 联系人分页列表 */
    @SaCheckPermission("crm:contact:list")
    @GetMapping("/page")
    public R<PageResultVO<FeCrmContact>> page(@RequestParam(defaultValue = "1") int pageNum,
                                               @RequestParam(defaultValue = "10") int pageSize,
                                               ContactQuery query) {
        PageResult<FeCrmContact> result = contactService.page(pageNum, pageSize, query);
        return R.ok(PageResultVO.of(result.getRows(), result.getTotal(), result.getPageNum(), result.getPageSize()));
    }

    /** 联系人列表（下拉选择用） */
    @SaCheckPermission("crm:contact:list")
    @GetMapping("/list")
    public R<List<FeCrmContact>> list(ContactQuery query) {
        return R.ok(contactService.list(query));
    }

    /** 联系人详情 */
    @SaCheckPermission("crm:contact:query")
    @GetMapping("/{id}")
    public R<FeCrmContact> detail(@PathVariable Long id) {
        return R.ok(contactService.detail(id));
    }

    /** 新增联系人 */
    @SaCheckPermission("crm:contact:add")
    @PostMapping
    public R<String> create(@RequestBody ContactCmd cmd) {
        // 必须用 R.ok("操作成功", String.valueOf(id))，不能用 R.ok(String.valueOf(id))：
        // 后者会命中 R.ok(String msg) 重载，把 ID 塞进 msg、data 仍是 null。
        return R.ok("操作成功", String.valueOf(contactService.create(cmd)));
    }

    /** 修改联系人 */
    @SaCheckPermission("crm:contact:edit")
    @PostMapping("/update")
    public R<Void> update(@RequestBody ContactCmd cmd) {
        contactService.update(cmd);
        return R.ok();
    }

    /** 删除联系人 */
    @SaCheckPermission("crm:contact:remove")
    @PostMapping("/{id}/remove")
    public R<Void> remove(@PathVariable Long id) {
        contactService.remove(id);
        return R.ok();
    }

    /**
     * 联系人操作日志（BP-12）。
     *
     * <p>联系人详情的「联系人动态」要把跟进与资料变更混在一条时间线上，
     * 这里就是资料变更那一半的数据源。
     * 权限沿用 {@code crm:contact:query}。
     *
     * @param id        联系人主键
     * @param pageNum   页码
     * @param pageSize  每页条数
     * @param timeStart 变更时间下界（含，yyyy-MM-dd HH:mm:ss），可空
     * @param timeEnd   变更时间上界（含，yyyy-MM-dd HH:mm:ss），可空
     */
    @SaCheckPermission("crm:contact:query")
    @GetMapping("/{id}/op-log")
    public R<PageResultVO<FeCrmBizChangeLog>> opLog(
            @PathVariable Long id,
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "10") int pageSize,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime timeStart,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime timeEnd) {
        PageResult<FeCrmBizChangeLog> result = contactService.opLog(id, pageNum, pageSize, timeStart, timeEnd);
        return R.ok(PageResultVO.of(result.getRows(), result.getTotal(), result.getPageNum(), result.getPageSize()));
    }
}
