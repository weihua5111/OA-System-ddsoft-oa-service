package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerTrainingPlanCancelCmd;
import org.flowengine.partner.application.cmd.PartnerTrainingPlanCmd;
import org.flowengine.partner.application.service.FePartnerTrainingPlanService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerTrainingPlan;
import org.flowengine.partner.domain.query.FePartnerTrainingPlanQuery;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 培训计划接口（契约 05 卷 §5.5：/partner/training/plan，list/create/start/complete/cancel）。
 *
 * <p>20261116-chenweihua：Controller 只接收 → 转发 → 组装返回。list 直接返回 TableDataInfo（顶层 rows），
 * 派生逾期字段由后端填充。create 回新 id（R.ok("操作成功", id)）；状态机动作回成功文案（R.okMsg）。
 * 权限段 partner:training:list/add/edit（与桥接 training 同段，菜单迁移随收尾批补）。
 * 与桥接 /partner/training（文本快照）是两套形状；id 路径按 String 接收经 PartnerIds 转 Long。</p>
 */
@Slf4j
@RestController("partnerTrainingPlanController")
@RequestMapping("/partner/training/plan")
@RequiredArgsConstructor
public class FePartnerTrainingPlanController {

    private final FePartnerTrainingPlanService planService;

    @SaCheckPermission("partner:training:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerTrainingPlan> list(@RequestParam(defaultValue = "1") int pageNum,
                                                     @RequestParam(defaultValue = "10") int pageSize,
                                                     FePartnerTrainingPlanQuery query) {
        PageResult<FePartnerTrainingPlan> result = planService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:training:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerTrainingPlanCmd cmd) {
        return R.ok("操作成功", String.valueOf(planService.create(cmd)));
    }

    @SaCheckPermission("partner:training:edit")
    @PostMapping("/{id}/start")
    public R<Void> start(@PathVariable String id) {
        return R.okMsg(planService.start(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:training:edit")
    @PostMapping("/{id}/complete")
    public R<Void> complete(@PathVariable String id) {
        return R.okMsg(planService.complete(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:training:edit")
    @PostMapping("/{id}/cancel")
    public R<Void> cancel(@PathVariable String id, @RequestBody PartnerTrainingPlanCancelCmd cmd) {
        String reason = cmd == null ? null : cmd.getReason();
        return R.okMsg(planService.cancel(PartnerIds.parse(id), reason));
    }
}