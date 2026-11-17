package org.flowengine.hr.api.talent;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.hr.application.talent.cmd.HrPerfCalibrateCmd;
import org.flowengine.hr.application.talent.cmd.HrPerfPlanCmd;
import org.flowengine.hr.application.talent.query.HrPerfPlanQuery;
import org.flowengine.hr.application.talent.service.HrPerfPlanApplicationService;
import org.flowengine.hr.application.talent.service.PerfEffectService;
import org.flowengine.hr.domain.common.HrIds;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.talent.entity.HrPerfPlan;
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
 * 绩效方案接口（B3 招聘绩效培训域资源 perfPlan）。
 * 20261117-chenweihua：映射依据——码值真源前端 perms.ts（hr:perf:* 3 码，T1 登记 menu_id 12443-12445）：
 * 读 hr:perf:view / 写 hr:perf:edit（plan.vue 页面级 PERF_VIEW 守卫+写入口 PERF_EDIT）。
 * 启用/关闭动作（启用前复核数据门）归后续专用端点，本层不建。
 * B3-T5 补 calibrate 校准动作（hr:perf:calibrate，批量等级调整 + distributionCheck 分布对照，
 * 联动归 PerfEffectService）；processInstanceId null 归一归服务层出参处理。
 * 出参实体透传（items/gradeRatios JsonBlock 桥接实体已标注；契约无 createBy/createTime，Minor-4 不涉及本资源）。
 * list 直接返回 TableDataInfo（顶层 rows）；id 路径按 String 接收（HrIds.parse）。显式 bean 名。
 */
@Slf4j
@RestController("hrPerfPlanController")
@RequestMapping("/hr/perfPlan")
@RequiredArgsConstructor
public class HrPerfPlanController {

    private final HrPerfPlanApplicationService perfPlanService;
    private final PerfEffectService perfEffectService;

    @SaCheckPermission("hr:perf:view")
    @GetMapping("/list")
    public TableDataInfo<HrPerfPlan> list(@RequestParam(defaultValue = "1") int pageNum,
                                          @RequestParam(defaultValue = "10") int pageSize,
                                          HrPerfPlanQuery query) {
        PageResult<HrPerfPlan> result = perfPlanService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("hr:perf:view")
    @GetMapping("/{id}")
    public R<HrPerfPlan> detail(@PathVariable String id) {
        return R.ok(perfPlanService.detail(HrIds.parse(id)));
    }

    @SaCheckPermission("hr:perf:edit")
    @PostMapping
    public R<String> create(@RequestBody HrPerfPlanCmd cmd) {
        return R.ok("操作成功", String.valueOf(perfPlanService.create(cmd)));
    }

    @SaCheckPermission("hr:perf:edit")
    @PutMapping
    public R<Void> update(@RequestBody HrPerfPlanCmd cmd) {
        perfPlanService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("hr:perf:edit")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        perfPlanService.remove(HrIds.parseList(ids));
        return R.ok();
    }

    /** 批量校准（方案×周期等级调整 + distributionCheck 分布对照，警示不阻断，单事务幂等），hr:perf:calibrate */
    @SaCheckPermission("hr:perf:calibrate")
    @PostMapping("/{id}/calibrate")
    public R<PerfEffectService.CalibrateResult> calibrate(@PathVariable String id,
                                                          @RequestBody HrPerfCalibrateCmd cmd) {
        return R.ok(perfEffectService.calibrate(HrIds.parse(id), cmd));
    }
}
