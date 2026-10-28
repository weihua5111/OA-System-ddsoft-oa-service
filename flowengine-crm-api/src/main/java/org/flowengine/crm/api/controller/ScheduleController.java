package org.flowengine.crm.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.crm.api.vo.PageResultVO;
import org.flowengine.crm.application.cmd.ScheduleCmd;
import org.flowengine.crm.application.service.ScheduleApplicationService;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmSchedule;
import org.flowengine.crm.domain.query.ScheduleQuery;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 日程接口（契约 §4.5）。
 * 20261026-chenweihua：Controller 只做参数接收 → 转发 → 组装返回，不写业务规则（规范 §1.1）。
 *
 * <p>20261026-chenweihua：显式指定 bean 名 —— 项目里已存在同名 ScheduleController，
 * 用默认 bean 名会在同一 Spring 上下文里撞名导致启动失败。
 */
@Slf4j
@RestController("crmScheduleController")
@RequestMapping("/crm/schedule")
@RequiredArgsConstructor
public class ScheduleController {

    private final ScheduleApplicationService scheduleService;

    /** 日程分页列表 */
    @SaCheckPermission("crm:schedule:list")
    @GetMapping("/page")
    public R<PageResultVO<FeCrmSchedule>> page(@RequestParam(defaultValue = "1") int pageNum,
                                                @RequestParam(defaultValue = "10") int pageSize,
                                                ScheduleQuery query) {
        PageResult<FeCrmSchedule> result = scheduleService.page(pageNum, pageSize, query);
        return R.ok(PageResultVO.of(result.getRows(), result.getTotal(), result.getPageNum(), result.getPageSize()));
    }

    /** 日程列表（下拉选择用） */
    @SaCheckPermission("crm:schedule:list")
    @GetMapping("/list")
    public R<List<FeCrmSchedule>> list(ScheduleQuery query) {
        return R.ok(scheduleService.list(query));
    }

    /** 日程详情 */
    @SaCheckPermission("crm:schedule:query")
    @GetMapping("/{id}")
    public R<FeCrmSchedule> detail(@PathVariable Long id) {
        return R.ok(scheduleService.detail(id));
    }

    /** 新建日程 */
    @SaCheckPermission("crm:schedule:add")
    @PostMapping
    public R<String> create(@RequestBody ScheduleCmd cmd) {
        // 必须用 R.ok("操作成功", String.valueOf(id))，不能 R.ok(String.valueOf(id))：
        // 后者会命中 R.ok(String msg) 重载，把 ID 塞进 msg、data 仍是 null。
        return R.ok("操作成功", String.valueOf(scheduleService.create(cmd)));
    }

    /** 修改日程 */
    @SaCheckPermission("crm:schedule:edit")
    @PostMapping("/update")
    public R<Void> update(@RequestBody ScheduleCmd cmd) {
        scheduleService.update(cmd);
        return R.ok();
    }

    /** 取消日程 */
    @SaCheckPermission("crm:schedule:edit")
    @PostMapping("/{id}/cancel")
    public R<Void> cancel(@PathVariable Long id) {
        scheduleService.cancel(id);
        return R.ok();
    }

    /** 删除日程 */
    @SaCheckPermission("crm:schedule:remove")
    @PostMapping("/{id}/remove")
    public R<Void> remove(@PathVariable Long id) {
        scheduleService.remove(id);
        return R.ok();
    }
}
