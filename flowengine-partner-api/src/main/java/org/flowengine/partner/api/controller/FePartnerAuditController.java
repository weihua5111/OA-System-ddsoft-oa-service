package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerAlertAcknowledgeCmd;
import org.flowengine.partner.application.cmd.PartnerAlertResolveCmd;
import org.flowengine.partner.application.cmd.PartnerAuditCancelCmd;
import org.flowengine.partner.application.cmd.PartnerAuditCompleteCmd;
import org.flowengine.partner.application.cmd.PartnerAuditFindingCmd;
import org.flowengine.partner.application.cmd.PartnerAuditPlanCmd;
import org.flowengine.partner.application.cmd.PartnerAuditRectifyCmd;
import org.flowengine.partner.application.cmd.PartnerAuditVerifyCmd;
import org.flowengine.partner.application.service.FePartnerAuditService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerAuditFinding;
import org.flowengine.partner.domain.entity.FePartnerAuditPlan;
import org.flowengine.partner.domain.entity.FePartnerMonitorAlert;
import org.flowengine.partner.domain.query.FePartnerAuditFindingQuery;
import org.flowengine.partner.domain.query.FePartnerAuditPlanQuery;
import org.flowengine.partner.domain.query.FePartnerMonitorAlertQuery;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 专项合规审计族接口（契约 05 卷 §5.7：/partner/audit，穷尽写端点 + 读面补充三 list）。
 *
 * <p>20261116-chenweihua：Controller 只接收 → 转发 → 组装返回。list 直接返回 TableDataInfo（顶层 rows）。
 * 族级复用标准动词权限（商机族先例）：三 list → partner:audit:list；计划/发现项创建 → partner:audit:add；
 * 其余动作 → partner:audit:edit（菜单迁移随收尾批补）。create 计划回新 id（R.ok("操作成功", id)）；
 * 发现项登记回成功文案（R.okMsg，整改期限后端算）；纯动作 R.ok()（成功 toast 前端自弹）。
 * id 路径按 String 接收经 PartnerIds 转 Long。</p>
 */
@Slf4j
@RestController("partnerAuditController")
@RequestMapping("/partner/audit")
@RequiredArgsConstructor
public class FePartnerAuditController {

    private final FePartnerAuditService auditService;

    // ==================== 审核计划 ====================

    @SaCheckPermission("partner:audit:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerAuditPlan> list(@RequestParam(defaultValue = "1") int pageNum,
                                                  @RequestParam(defaultValue = "10") int pageSize,
                                                  FePartnerAuditPlanQuery query) {
        PageResult<FePartnerAuditPlan> result = auditService.pagePlan(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:audit:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerAuditPlanCmd cmd) {
        return R.ok("操作成功", String.valueOf(auditService.createPlan(cmd)));
    }

    @SaCheckPermission("partner:audit:edit")
    @PostMapping("/{id}/start")
    public R<Void> start(@PathVariable String id) {
        auditService.startPlan(PartnerIds.parse(id));
        return R.ok();
    }

    @SaCheckPermission("partner:audit:edit")
    @PostMapping("/{id}/complete")
    public R<Void> complete(@PathVariable String id, @RequestBody PartnerAuditCompleteCmd cmd) {
        auditService.completePlan(PartnerIds.parse(id), cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:audit:edit")
    @PostMapping("/{id}/cancel")
    public R<Void> cancel(@PathVariable String id, @RequestBody(required = false) PartnerAuditCancelCmd cmd) {
        auditService.cancelPlan(PartnerIds.parse(id), cmd == null ? null : cmd.getReason());
        return R.ok();
    }

    // ==================== 发现项整改闭环 ====================

    @SaCheckPermission("partner:audit:list")
    @GetMapping("/finding/list")
    public TableDataInfo<FePartnerAuditFinding> findingList(@RequestParam(defaultValue = "1") int pageNum,
                                                            @RequestParam(defaultValue = "10") int pageSize,
                                                            FePartnerAuditFindingQuery query) {
        PageResult<FePartnerAuditFinding> result = auditService.pageFinding(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:audit:add")
    @PostMapping("/finding")
    public R<Void> createFinding(@RequestBody PartnerAuditFindingCmd cmd) {
        return R.okMsg(auditService.createFinding(cmd));
    }

    @SaCheckPermission("partner:audit:edit")
    @PostMapping("/finding/{id}/rectify")
    public R<Void> rectify(@PathVariable String id, @RequestBody(required = false) PartnerAuditRectifyCmd cmd) {
        auditService.rectifyFinding(PartnerIds.parse(id), cmd == null ? null : cmd.getNote());
        return R.ok();
    }

    @SaCheckPermission("partner:audit:edit")
    @PostMapping("/finding/{id}/verify")
    public R<Void> verify(@PathVariable String id, @RequestBody PartnerAuditVerifyCmd cmd) {
        auditService.verifyFinding(PartnerIds.parse(id), cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:audit:edit")
    @PostMapping("/finding/{id}/close")
    public R<Void> close(@PathVariable String id) {
        auditService.closeFinding(PartnerIds.parse(id));
        return R.ok();
    }

    // ==================== 监控告警 ====================

    @SaCheckPermission("partner:audit:list")
    @GetMapping("/alert/list")
    public TableDataInfo<FePartnerMonitorAlert> alertList(@RequestParam(defaultValue = "1") int pageNum,
                                                          @RequestParam(defaultValue = "10") int pageSize,
                                                          FePartnerMonitorAlertQuery query) {
        PageResult<FePartnerMonitorAlert> result = auditService.pageAlert(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:audit:edit")
    @PostMapping("/alert/{id}/acknowledge")
    public R<Void> acknowledge(@PathVariable String id, @RequestBody(required = false) PartnerAlertAcknowledgeCmd cmd) {
        auditService.acknowledgeAlert(PartnerIds.parse(id), cmd == null ? null : cmd.getHandler());
        return R.ok();
    }

    @SaCheckPermission("partner:audit:edit")
    @PostMapping("/alert/{id}/resolve")
    public R<Void> resolve(@PathVariable String id, @RequestBody PartnerAlertResolveCmd cmd) {
        auditService.resolveAlert(PartnerIds.parse(id), cmd);
        return R.ok();
    }
}