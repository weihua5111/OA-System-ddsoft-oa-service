package org.flowengine.hr.api.talent;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.hr.application.talent.cmd.HrTrainingEnrollmentCmd;
import org.flowengine.hr.application.talent.query.HrTrainingEnrollmentQuery;
import org.flowengine.hr.application.talent.service.HrTrainingEnrollmentApplicationService;
import org.flowengine.hr.domain.common.HrIds;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.talent.entity.HrTrainingEnrollment;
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
 * 培训报名接口（B3 招聘绩效培训域资源 trainingEnrollment）。
 * 20261117-chenweihua：映射依据——码值真源前端 perms.ts（hr:trn:* 2 码，T1 登记 menu_id 12446-12447）：
 * 读 hr:trn:view；报名（POST）hr:trn:view——员工自助照前端（enrollment.vue「employee 仅本人报名
 * TRN_VIEW+userId，不放开 EDIT」）；签到/完成登记/取消（通用 PUT 状态机）与删除挂 hr:trn:edit
 * （enrollment.vue I1「签到/完成登记/他人取消后台态按 TRN_EDIT 码走」）。
 * 员工本人取消在前端属 view 级入口，通用 PUT 限 edit 码——B3-T5 补专用取消端点承接（hr:trn:view，
 * 服务层本人或 TRN_EDIT 维护权校验，enrollment.vue canCancel）。
 * completed 学分档案沉淀与 creditsSum 联动挂点见服务层注释（hr_training_record 未建表预留）。
 * 出参实体透传（certificate JsonBlock 桥接实体已标注；契约无 createBy/createTime，Minor-4 不涉及本资源）。
 * list 直接返回 TableDataInfo（顶层 rows）；id 路径按 String 接收（HrIds.parse）。显式 bean 名。
 */
@Slf4j
@RestController("hrTrainingEnrollmentController")
@RequestMapping("/hr/trainingEnrollment")
@RequiredArgsConstructor
public class HrTrainingEnrollmentController {

    private final HrTrainingEnrollmentApplicationService trainingEnrollmentService;

    @SaCheckPermission("hr:trn:view")
    @GetMapping("/list")
    public TableDataInfo<HrTrainingEnrollment> list(@RequestParam(defaultValue = "1") int pageNum,
                                                    @RequestParam(defaultValue = "10") int pageSize,
                                                    HrTrainingEnrollmentQuery query) {
        PageResult<HrTrainingEnrollment> result = trainingEnrollmentService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("hr:trn:view")
    @GetMapping("/{id}")
    public R<HrTrainingEnrollment> detail(@PathVariable String id) {
        return R.ok(trainingEnrollmentService.detail(HrIds.parse(id)));
    }

    /** 报名（员工自助 hr:trn:view 照前端；启用中计划+三键防重+名额门在服务层） */
    @SaCheckPermission("hr:trn:view")
    @PostMapping
    public R<String> create(@RequestBody HrTrainingEnrollmentCmd cmd) {
        return R.ok("操作成功", String.valueOf(trainingEnrollmentService.create(cmd)));
    }

    /** 签到/完成登记/取消（状态机在服务层；执行管理动作挂 edit 码照 enrollment.vue I1） */
    @SaCheckPermission("hr:trn:edit")
    @PutMapping
    public R<Void> update(@RequestBody HrTrainingEnrollmentCmd cmd) {
        trainingEnrollmentService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("hr:trn:edit")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        trainingEnrollmentService.remove(HrIds.parseList(ids));
        return R.ok();
    }

    /**
     * 自助取消（hr:trn:view，enrollment.vue canCancel/cancelEnroll）：服务层本人或 TRN_EDIT 维护权校验，
     * 仅 enrolled 可取消、cancelled 幂等短路、释放名额；非本人非维护权拒。
     */
    @SaCheckPermission("hr:trn:view")
    @PostMapping("/{id}/cancel")
    public R<Void> cancel(@PathVariable String id) {
        trainingEnrollmentService.cancel(HrIds.parse(id));
        return R.ok();
    }
}
