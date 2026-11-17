package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerExitApproveCmd;
import org.flowengine.partner.application.cmd.PartnerExitCancelCmd;
import org.flowengine.partner.application.cmd.PartnerExitCompleteCmd;
import org.flowengine.partner.application.cmd.PartnerExitCreateCmd;
import org.flowengine.partner.application.cmd.PartnerRecoveryCmd;
import org.flowengine.partner.application.cmd.PartnerRecoveryHandleCmd;
import org.flowengine.partner.application.cmd.PartnerSuccessorCmd;
import org.flowengine.partner.application.dto.PartnerExitCheckItem;
import org.flowengine.partner.application.service.FePartnerExitService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerExitCase;
import org.flowengine.partner.domain.entity.FePartnerRecoveryItem;
import org.flowengine.partner.domain.entity.FePartnerSuccessorPlan;
import org.flowengine.partner.domain.query.FePartnerExitCaseQuery;
import org.flowengine.partner.domain.query.FePartnerRecoveryItemQuery;
import org.flowengine.partner.domain.query.FePartnerSuccessorPlanQuery;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 退出流程族接口（契约 05 卷 §5.8：/partner/exit，穷尽写端点 + 读面补充三 list + 前置清单）。
 *
 * <p>20261116-chenweihua：Controller 只接收 → 转发 → 组装返回。list 直接返回 TableDataInfo（顶层 rows）。
 * 族级复用标准动词权限（audit/商机族先例）：三 list + checklist → partner:exit:list；案件/承接/回收创建 → partner:exit:add；
 * 其余动作 → partner:exit:edit（菜单迁移随收尾批补）。create 案件/承接/回收回新 id（R.ok("操作成功", id)）；
 * submit 回含阻塞项数的成功文案（R.okMsg，阻塞数后端算）；checklist 回 R&lt;List&gt;（后端算 7 项）；纯动作 R.ok()。
 * id 路径按 String 接收经 PartnerIds 转 Long。cmd 体一律 required=false 透传，null 守卫文案由服务层给出。</p>
 */
@Slf4j
@RestController("partnerExitController")
@RequestMapping("/partner/exit")
@RequiredArgsConstructor
public class FePartnerExitController {

    private final FePartnerExitService exitService;

    // ==================== 退出案件 ====================

    @SaCheckPermission("partner:exit:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerExitCase> list(@RequestParam(defaultValue = "1") int pageNum,
                                                 @RequestParam(defaultValue = "10") int pageSize,
                                                 FePartnerExitCaseQuery query) {
        PageResult<FePartnerExitCase> result = exitService.pageCase(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:exit:add")
    @PostMapping
    public R<String> create(@RequestBody(required = false) PartnerExitCreateCmd cmd) {
        return R.ok("操作成功", String.valueOf(exitService.createCase(cmd)));
    }

    @SaCheckPermission("partner:exit:list")
    @GetMapping("/{id}/checklist")
    public R<List<PartnerExitCheckItem>> checklist(@PathVariable String id) {
        return R.ok(exitService.checklist(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:exit:edit")
    @PostMapping("/{id}/submit")
    public R<Void> submit(@PathVariable String id) {
        return R.okMsg(exitService.submitCase(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:exit:edit")
    @PostMapping("/{id}/approve")
    public R<Void> approve(@PathVariable String id, @RequestBody(required = false) PartnerExitApproveCmd cmd) {
        exitService.approveCase(PartnerIds.parse(id), cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:exit:edit")
    @PostMapping("/{id}/cancel")
    public R<Void> cancel(@PathVariable String id, @RequestBody(required = false) PartnerExitCancelCmd cmd) {
        exitService.cancelCase(PartnerIds.parse(id), cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:exit:edit")
    @PostMapping("/{id}/start")
    public R<Void> start(@PathVariable String id) {
        exitService.startCase(PartnerIds.parse(id));
        return R.ok();
    }

    @SaCheckPermission("partner:exit:edit")
    @PostMapping("/{id}/complete")
    public R<Void> complete(@PathVariable String id, @RequestBody(required = false) PartnerExitCompleteCmd cmd) {
        exitService.completeCase(PartnerIds.parse(id), cmd);
        return R.ok();
    }

    // ==================== 承接方案 ====================

    @SaCheckPermission("partner:exit:list")
    @GetMapping("/successor/list")
    public TableDataInfo<FePartnerSuccessorPlan> successorList(@RequestParam(defaultValue = "1") int pageNum,
                                                               @RequestParam(defaultValue = "10") int pageSize,
                                                               FePartnerSuccessorPlanQuery query) {
        PageResult<FePartnerSuccessorPlan> result = exitService.pageSuccessor(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:exit:add")
    @PostMapping("/successor")
    public R<String> createSuccessor(@RequestBody(required = false) PartnerSuccessorCmd cmd) {
        return R.ok("操作成功", String.valueOf(exitService.createSuccessor(cmd)));
    }

    @SaCheckPermission("partner:exit:edit")
    @PostMapping("/successor/{id}/confirm")
    public R<Void> confirmSuccessor(@PathVariable String id) {
        exitService.confirmSuccessor(PartnerIds.parse(id));
        return R.ok();
    }

    @SaCheckPermission("partner:exit:edit")
    @PostMapping("/successor/{id}/activate")
    public R<Void> activateSuccessor(@PathVariable String id) {
        exitService.activateSuccessor(PartnerIds.parse(id));
        return R.ok();
    }

    @SaCheckPermission("partner:exit:edit")
    @PostMapping("/successor/{id}/remove")
    public R<Void> removeSuccessor(@PathVariable String id) {
        exitService.removeSuccessor(PartnerIds.parse(id));
        return R.ok();
    }

    // ==================== 资产回收 ====================

    @SaCheckPermission("partner:exit:list")
    @GetMapping("/recovery/list")
    public TableDataInfo<FePartnerRecoveryItem> recoveryList(@RequestParam(defaultValue = "1") int pageNum,
                                                             @RequestParam(defaultValue = "10") int pageSize,
                                                             FePartnerRecoveryItemQuery query) {
        PageResult<FePartnerRecoveryItem> result = exitService.pageRecovery(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:exit:add")
    @PostMapping("/recovery")
    public R<String> createRecovery(@RequestBody(required = false) PartnerRecoveryCmd cmd) {
        return R.ok("操作成功", String.valueOf(exitService.createRecovery(cmd)));
    }

    @SaCheckPermission("partner:exit:edit")
    @PostMapping("/recovery/{id}/handle")
    public R<Void> handleRecovery(@PathVariable String id, @RequestBody(required = false) PartnerRecoveryHandleCmd cmd) {
        exitService.handleRecovery(PartnerIds.parse(id), cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:exit:edit")
    @PostMapping("/recovery/{id}/recover")
    public R<Void> recoverItem(@PathVariable String id, @RequestBody(required = false) PartnerRecoveryHandleCmd cmd) {
        exitService.recoverItem(PartnerIds.parse(id), cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:exit:edit")
    @PostMapping("/recovery/{id}/write-off")
    public R<Void> writeOffItem(@PathVariable String id, @RequestBody(required = false) PartnerRecoveryHandleCmd cmd) {
        exitService.writeOffItem(PartnerIds.parse(id), cmd);
        return R.ok();
    }
}