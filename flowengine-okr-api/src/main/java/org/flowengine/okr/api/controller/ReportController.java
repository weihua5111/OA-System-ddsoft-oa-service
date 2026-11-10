package org.flowengine.okr.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.okr.application.service.ReportApplicationService;
import org.flowengine.okr.domain.entity.FeOkrReport;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * OKR 报告接口：目标/关键结果的日报、周报、月报、复盘。
 *
 * <p>20261110-chenweihua：Bean 名显式带 okr 前缀 —— flowengine-api 里存在同名 Controller
 * 时 Spring 默认 bean 名（reportController）会与其它业务域撞名导致启动失败。
 *
 * <p>口径沿用关联/阻塞项接口：读走 GET、写一律 POST（即便语义是"改/删"），
 * 避免同一份数据在浏览器历史里留下可重放的 GET 写操作。
 *
 * <p>报告与项目、日程、合同等业务对象的挂接不在本接口：那一层由 /okr/relation 承载，
 * 报告的 source_type + source_id 与它的源对象语义同构，前端直接复用关联选择器。
 */
@Slf4j
@RestController("okrReportController")
@RequestMapping("/okr/report")
@RequiredArgsConstructor
public class ReportController {

    private final ReportApplicationService reportService;

    /** 某对象（objective / key_result）下的报告列表，按周期倒序 */
    @SaCheckPermission("okr:report:list")
    @GetMapping("/list/{sourceType}/{sourceId}")
    public R<List<FeOkrReport>> list(@PathVariable String sourceType, @PathVariable Long sourceId) {
        return R.ok(reportService.listBySource(sourceType, sourceId));
    }

    /** 报告详情 */
    @SaCheckPermission("okr:report:list")
    @GetMapping("/{id}")
    public R<FeOkrReport> detail(@PathVariable Long id) {
        return R.ok(reportService.detail(id));
    }

    /** 新增报告（不传 status 默认落草稿） */
    @SaCheckPermission("okr:report:add")
    @PostMapping
    public R<Long> add(@RequestBody FeOkrReport report) {
        return R.ok(reportService.add(report));
    }

    /** 修改报告正文与周期 */
    @SaCheckPermission("okr:report:edit")
    @PostMapping("/{id}/update")
    public R<Void> update(@PathVariable Long id, @RequestBody FeOkrReport report) {
        reportService.update(id, report);
        return R.ok();
    }

    /** 草稿提交 */
    @SaCheckPermission("okr:report:edit")
    @PostMapping("/{id}/submit")
    public R<Void> submit(@PathVariable Long id) {
        reportService.submit(id);
        return R.ok();
    }

    /** 删除报告 */
    @SaCheckPermission("okr:report:remove")
    @PostMapping("/{id}/remove")
    public R<Void> remove(@PathVariable Long id) {
        reportService.remove(id);
        return R.ok();
    }
}
