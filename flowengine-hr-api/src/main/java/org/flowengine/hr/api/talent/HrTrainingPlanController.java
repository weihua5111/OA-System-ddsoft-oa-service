package org.flowengine.hr.api.talent;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.hr.application.talent.cmd.HrTrainingPlanCmd;
import org.flowengine.hr.application.talent.query.HrTrainingPlanQuery;
import org.flowengine.hr.application.talent.service.HrTrainingPlanApplicationService;
import org.flowengine.hr.domain.common.HrIds;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.talent.entity.HrTrainingPlan;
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
 * 培训计划接口（B3 招聘绩效培训域资源 trainingPlan）。
 * 20261117-chenweihua：映射依据——码值真源前端 perms.ts（hr:trn:* 2 码，T1 登记 menu_id 12446-12447）：
 * 读 hr:trn:view / 写 hr:trn:edit（training/plan.vue 页面级 TRN_VIEW 守卫+写入口 TRN_EDIT，
 * 演示态收窄 hrAdmin 属前端展示门，后台态按码走后端限权）。
 * 启用/关闭动作（启用前复核数据门）归 T5 专用端点，本层不建。
 * 出参实体透传（courseIds/scopeDeptIds JsonBlock 桥接实体已标注；契约无 createBy/createTime，Minor-4 不涉及本资源）。
 * list 直接返回 TableDataInfo（顶层 rows）；id 路径按 String 接收（HrIds.parse）。显式 bean 名。
 */
@Slf4j
@RestController("hrTrainingPlanController")
@RequestMapping("/hr/trainingPlan")
@RequiredArgsConstructor
public class HrTrainingPlanController {

    private final HrTrainingPlanApplicationService trainingPlanService;

    @SaCheckPermission("hr:trn:view")
    @GetMapping("/list")
    public TableDataInfo<HrTrainingPlan> list(@RequestParam(defaultValue = "1") int pageNum,
                                              @RequestParam(defaultValue = "10") int pageSize,
                                              HrTrainingPlanQuery query) {
        PageResult<HrTrainingPlan> result = trainingPlanService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("hr:trn:view")
    @GetMapping("/{id}")
    public R<HrTrainingPlan> detail(@PathVariable String id) {
        return R.ok(trainingPlanService.detail(HrIds.parse(id)));
    }

    @SaCheckPermission("hr:trn:edit")
    @PostMapping
    public R<String> create(@RequestBody HrTrainingPlanCmd cmd) {
        return R.ok("操作成功", String.valueOf(trainingPlanService.create(cmd)));
    }

    @SaCheckPermission("hr:trn:edit")
    @PutMapping
    public R<Void> update(@RequestBody HrTrainingPlanCmd cmd) {
        trainingPlanService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("hr:trn:edit")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        trainingPlanService.remove(HrIds.parseList(ids));
        return R.ok();
    }
}
