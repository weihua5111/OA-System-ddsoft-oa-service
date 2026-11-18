package org.flowengine.hr.api.talent;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.hr.application.talent.cmd.HrPerfTaskCmd;
import org.flowengine.hr.application.talent.query.HrPerfTaskQuery;
import org.flowengine.hr.application.talent.service.HrPerfTaskApplicationService;
import org.flowengine.hr.application.talent.service.PerfEffectService;
import org.flowengine.hr.domain.common.HrIds;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.talent.entity.HrPerfTask;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 绩效任务接口（B3 招聘绩效培训域资源 perfTask）。
 * 20261117-chenweihua：映射依据——码值真源前端 perms.ts（hr:perf:* 3 码，T1 登记 menu_id 12443-12445）：
 * 读 hr:perf:view / 评分写 hr:perf:edit（task.vue 页面级 PERF_VIEW 守卫；自评/上级评/校准登记经通用 PUT
 * 按服务层状态门分支：pending→selfDone→managerDone→calibrated）。
 * confirm 结果确认（calibrated→confirmed 联动：系数/调薪建议/档案时间线/处分提示）归 T5
 * PerfEffectService 专用端点（hr:perf:calibrate，R1 裁决：前端真源 calibration.vue confirmResult
 * 复核 PERF_CALIBRATE；deptManager 持 EDIT 无 CALIBRATE，不得放宽），通用 update 服务层拒绝
 * confirmed（无副作用红线）。
 * 出参实体透传（items JsonBlock 桥接实体已标注；契约无 createBy/createTime，Minor-4 不涉及本资源）。
 * list 直接返回 TableDataInfo（顶层 rows）；id 路径按 String 接收（HrIds.parse）。显式 bean 名。
 */
@Slf4j
@RestController("hrPerfTaskController")
@RequestMapping("/hr/perfTask")
@RequiredArgsConstructor
public class HrPerfTaskController {

    private final HrPerfTaskApplicationService perfTaskService;
    private final PerfEffectService perfEffectService;

    @SaCheckPermission("hr:perf:view")
    @GetMapping("/list")
    public TableDataInfo<HrPerfTask> list(@RequestParam(defaultValue = "1") int pageNum,
                                          @RequestParam(defaultValue = "10") int pageSize,
                                          HrPerfTaskQuery query) {
        PageResult<HrPerfTask> result = perfTaskService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("hr:perf:view")
    @GetMapping("/{id}")
    public R<HrPerfTask> detail(@PathVariable String id) {
        return R.ok(perfTaskService.detail(HrIds.parse(id)));
    }

    /** 单人生成（仅启用中方案+同方案同期间同人去重，items 方案权重快照，状态 pending） */
    @SaCheckPermission("hr:perf:edit")
    @PostMapping
    public R<String> create(@RequestBody HrPerfTaskCmd cmd) {
        return R.ok("操作成功", String.valueOf(perfTaskService.create(cmd)));
    }

    /** 评分登记（自评/上级评/校准按服务层状态门分支；confirmed 归 T5） */
    @SaCheckPermission("hr:perf:edit")
    @PutMapping
    public R<Void> update(@RequestBody HrPerfTaskCmd cmd) {
        perfTaskService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("hr:perf:edit")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        perfTaskService.remove(HrIds.parseList(ids));
        return R.ok();
    }

    /** 结果确认（calibrated→confirmed + 系数/调薪建议/档案时间线/处分提示，单事务幂等），hr:perf:calibrate（R1 裁决对齐 calibration.vue confirmResult） */
    @SaCheckPermission("hr:perf:calibrate")
    @PostMapping("/{id}/confirm")
    public R<PerfEffectService.ConfirmResult> confirm(@PathVariable String id) {
        return R.ok(perfEffectService.confirm(HrIds.parse(id)));
    }
}
