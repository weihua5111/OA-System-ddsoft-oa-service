package org.flowengine.crm.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.crm.api.vo.PageResultVO;
import org.flowengine.crm.application.cmd.WorkReportCmd;
import org.flowengine.crm.application.service.WorkReportApplicationService;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmWorkReport;
import org.flowengine.crm.domain.query.WorkReportQuery;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 工作报告接口（契约 §4.5）。
 * 20261026-chenweihua：Controller 只做参数接收 → 转发 → 组装返回，不写业务规则（规范 §1.1）。
 *
 * <p>20261026-chenweihua：显式指定 bean 名 —— 项目里已存在同名 WorkReportController，
 * 用默认 bean 名会在同一 Spring 上下文里撞名导致启动失败。
 */
@Slf4j
@RestController("crmWorkReportController")
@RequestMapping("/crm/work-report")
@RequiredArgsConstructor
public class WorkReportController {

    private final WorkReportApplicationService workReportService;

    /** 工作报告分页列表 */
    @SaCheckPermission("crm:work-report:list")
    @GetMapping("/page")
    public R<PageResultVO<FeCrmWorkReport>> page(@RequestParam(defaultValue = "1") int pageNum,
                                                  @RequestParam(defaultValue = "10") int pageSize,
                                                  WorkReportQuery query) {
        PageResult<FeCrmWorkReport> result = workReportService.page(pageNum, pageSize, query);
        return R.ok(PageResultVO.of(result.getRows(), result.getTotal(), result.getPageNum(), result.getPageSize()));
    }

    /** 工作报告列表（下拉选择用） */
    @SaCheckPermission("crm:work-report:list")
    @GetMapping("/list")
    public R<List<FeCrmWorkReport>> list(WorkReportQuery query) {
        return R.ok(workReportService.list(query));
    }

    /** 工作报告详情 */
    @SaCheckPermission("crm:work-report:query")
    @GetMapping("/{id}")
    public R<FeCrmWorkReport> detail(@PathVariable Long id) {
        return R.ok(workReportService.detail(id));
    }

    /** 提交工作报告 */
    @SaCheckPermission("crm:work-report:add")
    @PostMapping
    public R<String> create(@RequestBody WorkReportCmd cmd) {
        // 必须用 R.ok("操作成功", String.valueOf(id))，不能 R.ok(String.valueOf(id))：
        // 后者会命中 R.ok(String msg) 重载，把 ID 塞进 msg、data 仍是 null。
        return R.ok("操作成功", String.valueOf(workReportService.create(cmd)));
    }

    /** 修改工作报告 */
    @SaCheckPermission("crm:work-report:edit")
    @PostMapping("/update")
    public R<Void> update(@RequestBody WorkReportCmd cmd) {
        workReportService.update(cmd);
        return R.ok();
    }

    /** 删除工作报告 */
    @SaCheckPermission("crm:work-report:remove")
    @PostMapping("/{id}/remove")
    public R<Void> remove(@PathVariable Long id) {
        workReportService.remove(id);
        return R.ok();
    }
}
