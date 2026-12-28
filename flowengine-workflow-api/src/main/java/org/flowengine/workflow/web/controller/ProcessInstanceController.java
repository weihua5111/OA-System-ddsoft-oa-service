package org.flowengine.workflow.web.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.dto.*;
import org.flowengine.workflow.application.workflow.service.*;
import org.flowengine.workflow.application.workflow.service.ProcessDefinitionApplicationService;
import org.flowengine.workflow.application.workflow.vo.*;
import org.flowengine.workflow.web.support.CurrentUser;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.security.utils.SecurityUtils;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.system.service.EventBackboneActionPort;
import org.flowengine.system.service.impl.D3AuditTrailService;
import org.flowengine.system.service.impl.D3ClassicRestAudit;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 流程实例控制器 *
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/workflow/process/instance")
@Tag(name = "流程实例管理", description = "流程实例相关接口")
public class ProcessInstanceController {

    private final ProcessInstanceApplicationService processInstanceApplicationService;
    private final ProcessInstanceStatisticsService statisticsService;
    private final WorkflowUrgeApplicationService workflowUrgeApplicationService;
    private final WorkflowSubscriptionApplicationService subscriptionService;
    private final WorkflowFavoriteApplicationService favoriteService;
    private final org.flowengine.workflow.application.workflow.service.FavoriteProcessApplicationService definitionFavoriteService;
    private final ProcessDefinitionApplicationService processDefinitionApplicationService;
    private final ProcessOperateLogService processOperateLogService;
    private final ProcessInstanceManagementService processInstanceManagementService;
    private final org.flowengine.workflow.application.workflow.service.ProcessMonitorApplicationService processMonitorApplicationService;

    /** B-12 双路径同源：经典渠道审计账本（可选注入，直接 new Controller 的旧单测不写审计）。 */
    @Autowired(required = false)
    private D3AuditTrailService auditTrail;

    /** B-12 双路径同源：经典渠道声明事件走 Event Backbone 事务 Outbox（可选注入）。 */
    @Autowired(required = false)
    private EventBackboneActionPort eventBackbone;

    public void setAuditTrail(D3AuditTrailService auditTrail) {
        this.auditTrail = auditTrail;
    }

    public void setEventBackbone(EventBackboneActionPort eventBackbone) {
        this.eventBackbone = eventBackbone;
    }

    // ==================== 基础功能 ====================

    @PostMapping("/start")
    @Operation(summary = "启动流程", description = "启动一个新的流程实例")
    @Transactional(rollbackFor = Exception.class)
    public R<ProcessInstanceVO> start(@Validated @RequestBody ProcessInstanceCreateDTO dto) {
        long startedNanos = System.nanoTime();
        // 发起人必须来自服务端认证上下文；X-User-Id 仅为兼容请求头，不作为身份凭据。
        // 系统代发应走独立、可审计的授权入口，不能由调用方自行指定 starter。
        String effectiveUserId = currentLoginIdOrNull();
        if (effectiveUserId == null || effectiveUserId.isBlank()) {
            log.warn("启动流程被拒绝：认证上下文中未获取到登录用户");
            throw new org.flowengine.common.core.exception.BusinessException("无法识别发起人，请重新登录后再发起流程");
        }
        log.info("启动流程请求: procKey={}, userId={}", dto.getProcKey(), effectiveUserId);
        ProcessInstanceVO result = processInstanceApplicationService.start(dto, effectiveUserId);
        recordClassicStartAuditAndEvent(dto, result, startedNanos);
        return R.ok(result);
    }

    @GetMapping("/start/form/{procKey}")
    @Operation(summary = "获取流程发起表单", description = "获取启动流程所需的表单配置")
    public R<String> getStartForm(
            @Parameter(description = "流程定义Key") @PathVariable String procKey) {
        log.info("获取流程发起表单: procKey={}", procKey);
        String formConfig = processInstanceApplicationService.getStartForm(procKey);
        return new R<>(R.SUCCESS, "success", formConfig);
    }

    @GetMapping("/definition/{procKey}")
    @Operation(summary = "获取流程定义", description = "根据流程Key获取流程定义详情")
    public R<InstInfoVO> getProcessDefinition(
            @Parameter(description = "流程定义Key") @PathVariable String procKey) {
        log.info("获取流程定义: procKey={}", procKey);
        InstInfoVO procInfo = processInstanceApplicationService.getProcessDefinition(procKey);
        return R.ok(procInfo);
    }

    @PostMapping("/start/form/save")
    @Operation(summary = "保存流程表单数据", description = "保存流程发起时的表单数据")
    public R<Void> saveFormData(
            @Parameter(description = "流程实例ID") @RequestParam String instId,
            @RequestBody Map<String, Object> formData) {
        log.info("保存表单数据: instId={}", instId);
        processInstanceApplicationService.saveFormData(instId, formData);
        return R.ok("success");
    }

    // 类级别 @RequestMapping 原本是双前缀
    //   {@code {"/workflow/process/instance", "/workflow/workflow/mine"}}
    //   Spring MVC 6 PathPatternParser 在双前缀下字面量路由与路径变量排序会冲突
    //   ——/workflow/process/instance/profile 命中不到 /profile 字面量
    //   (它跟 /{instId} 排序歧义)，跌到 ResourceHttpRequestHandler 抛 NoResourceFoundException。
    //   修复：去掉 dead 的 /workflow/workflow/mine 前缀（实测前端用的是 /workflow/process/instance/my，
    //   没有 API 调 /workflow/workflow/mine），消除双前缀导致的 PathPattern 排序异常。
    @GetMapping("/{instId}")
    @Operation(summary = "获取流程实例", description = "根据实例ID获取流程实例详情")
    // 匿名面靠全局 checkLogin 兜住，这里显式声明是第二道，
    // 真正的归属判定在服务层 ProcessInstanceApplicationService#getByInstId。
    @SaCheckLogin
    public R<InstInfoVO> getByInstId(@Parameter(description = "流程实例ID") @PathVariable String instId) {
        return R.ok(processInstanceApplicationService.getByInstId(instId));
    }

    @GetMapping("/page")
    @Operation(summary = "分页查询流程实例", description = "分页查询流程实例列表")
    public R<List<InstInfoVO>> queryPage(@Validated ProcessInstanceQueryDTO query) {
        return R.ok(processInstanceApplicationService.queryPage(query));
    }

    @GetMapping("/list")
    @Operation(summary = "查询流程实例列表", description = "查询流程实例列表（兼容旧接口 /process/getAllInstList）")
    public R<List<InstInfoVO>> list(
            @Parameter(description = "当前用户ID") @RequestParam(required = false) String me,
            @Parameter(description = "部门ID") @RequestParam(required = false) String deptId,
            @Parameter(description = "状态") @RequestParam(required = false) String status,
            @Parameter(description = "页码") @RequestParam(required = false, defaultValue = "1") Integer page,
            @Parameter(description = "每页数量") @RequestParam(required = false, defaultValue = "20") Integer size) {
        log.info("查询流程实例列表: me={}, deptId={}, status={}, page={}, size={}", me, deptId, status, page, size);
        ProcessInstanceQueryDTO query = new ProcessInstanceQueryDTO();
        me = CurrentUser.id(me);
        query.setStarter(me);
        query.setStatus(status != null && !status.isBlank() ? Integer.valueOf(status) : null);
        query.setPageNum(page);
        query.setPageSize(size);
        List<InstInfoVO> list = processInstanceApplicationService.queryPage(query);
        return R.ok(list);
    }

    // ========== A1: 实例选择器数据==========

    @GetMapping("/selector")
    @Operation(summary = "获取实例选择器数据", description = "获取实例选择器数据（兼容旧接口 /process/getSelectorDataInstList）")
    public R<List<ProcessInstanceSelectorVO>> getSelectorDataInstList(@Validated ProcessInstanceSelectorDTO dto) {
        log.info("获取实例选择器数据: procId={}, keyword={}, status={}", dto.getProcId(), dto.getKeyword(), dto.getStatus());
        List<ProcessInstanceSelectorVO> list = processInstanceApplicationService.getSelectorDataInstList(dto);
        return R.ok(list);
    }

    // ========== A2: 实例profile概要 ==========

    @GetMapping("/profile")
    @Operation(summary = "获取流程概况", description = "获取流程实例的详细信息如等（兼容旧接口 /process/inst/profile）")
    public R<ProcessInstanceProfileVO> getProfile(
            @Parameter(description = "流程定义ID") @RequestParam(required = false) String procId,
            @Parameter(description = "实例ID") @RequestParam(required = false) String instId,
            @Parameter(description = "步骤ID") @RequestParam(required = false) String stepId,
            @Parameter(description = "任务ID") @RequestParam(required = false) String taskId,
            // 用户手动切换的步骤 ID（用户在步骤条上点击切换时传入）。
            // 传入时优先按该 step 取 stepSetting（formConfig/funList/flag 等）。
            // 不传则走 curStepId 聚合所有 step 的第一个非空值（保持原默认行为）。
            @Parameter(description = "手动切换的步骤ID（可选，详情页步骤条点击切换时传入）")
            @RequestParam(required = false) String activeStepId) {
        log.info("获取流程概况: procId={}, instId={}, stepId={}, taskId={}, activeStepId={}",
                procId, instId, stepId, taskId, activeStepId);
        ProcessInstanceProfileVO profile = processInstanceApplicationService.getProfileDetail(procId, instId, stepId, taskId, activeStepId);
        return R.ok(profile);
    }

    // ========== A3: 更新工作名称 ==========

    @PutMapping("/{instId}/workName")
    @Operation(summary = "更新工作名称", description = "更新流程实例的工作名称（兼容旧接口 /process/updateProcInstWorkName）")
    public R<Void> updateWorkName(
            @PathVariable String instId,
            @RequestParam String workName) {
        // 改写实例标题属管理动作，模块内无已注册实例管理权限点，内联管理员守卫
        assertInstanceManageAdmin();
        log.info("更新工作名称: instId={}, workName={}", instId, workName);
        processInstanceApplicationService.updateWorkName(instId, workName);
        return R.ok("success");
    }

    // ========== A4-A7: 统计功能（委托给统计服务）==========

    @GetMapping("/statistics/overall")
    @Operation(summary = "全局待办统计", description = "统计所有用户的待办总数（兼容旧接口 /process/countDoAndDealInstNumOverall）")
    public R<ProcessInstanceStatisticsDTO> countDoAndDealInstNumOverall() {
        return R.ok(statisticsService.countDoAndDealInstNumOverall());
    }

    @GetMapping("/statistics/group/{groupId}")
    @Operation(summary = "按分组统计待办数", description = "按部门、按分组统计待办数量（兼容旧接口 /process/countDoAndDealInstNumByGroupId）")
    public R<ProcessInstanceStatisticsDTO> countDoAndDealInstNumByGroupId(
            @PathVariable String groupId) {
        return R.ok(statisticsService.countDoAndDealInstNumByGroupId(groupId));
    }

    @PostMapping("/statistics/optimized")
    @Operation(summary = "优化批量统计", description = "优化后的统计编辑（兼容旧接口 /process/countDoAndDealInstNumOptimized）")
    public R<BatchStatisticsResultDTO> countDoAndDealInstNumOptimized(@RequestBody List<String> userIds) {
        return R.ok(statisticsService.countDoAndDealInstNumOptimized(userIds));
    }

    @PostMapping("/statistics/batch")
    @Operation(summary = "批量统计", description = "批量查询多个用户的待办数量（兼容旧接口 /process/countDoAndDealInstNumBatch）")
    public R<BatchStatisticsResultDTO> countDoAndDealInstNumBatch(@RequestBody List<String> userIds) {
        return R.ok(statisticsService.countDoAndDealInstNumBatch(userIds));
    }

    // ========== A8: 删除流程实例（彻底删除）==========

    @PostMapping("/delete")
    @Operation(summary = "删除流程实例（彻底删除）", description = "删除指定流程实例（兼容旧接口 /process/deleteProcessInst）")
    public R<Void> deleteProcessInst(@Valid @RequestBody DeleteProcessInstDTO dto) {
        // 彻底删除实例属管理动作，内联管理员守卫
        assertInstanceManageAdmin();
        log.info("删除流程实例请求: instId={}, reason={}", dto.getInstId(), dto.getReason());
        processInstanceApplicationService.deleteProcessInst(dto.getInstId(), dto.getReason(), dto.getOperatorId());
        // 删除操作补记监控操作日志，操作人取认证上下文（与其余运维端点同口径）
        recordMonitorLog(dto.getInstId(), null, currentLoginIdOrNull(), "DELETE", "监控删除流程", "SUCCESS");
        return R.ok("success");
    }

    // ========== A9: 恢复流程实例 ==========

    @PostMapping("/restore")
    @Operation(summary = "恢复流程实例", description = "恢复已删除的流程实例（兼容旧接口 /process/restoreProcessInst）")
    public R<Void> restoreProcessInst(@Valid @RequestBody RestoreProcessInstDTO dto) {
        // 恢复已删除实例属管理动作，内联管理员守卫
        assertInstanceManageAdmin();
        log.info("恢复流程实例请求: instId={}", dto.getInstId());
        processInstanceApplicationService.restoreProcessInst(dto.getInstId(), dto.getOperatorId());
        // 恢复操作补记监控操作日志，操作人取认证上下文
        recordMonitorLog(dto.getInstId(), null, currentLoginIdOrNull(), "RESTORE", "监控恢复已删除流程", "SUCCESS");
        return R.ok("success");
    }

    // ========== A10: 逻辑删除实例 ==========

    @DeleteMapping("/{instId}/logic")
    @Operation(summary = "逻辑删除流程", description = "将流程实例标记为已删除（兼容旧接口 /process/deleteLogic）")
    public R<Void> deleteLogic(@PathVariable String instId) {
        // 逻辑删除实例属管理动作，内联管理员守卫
        assertInstanceManageAdmin();
        log.info("逻辑删除流程请求: instId={}", instId);
        processInstanceApplicationService.deleteLogic(instId);
        // 逻辑删除操作补记监控操作日志，操作人取认证上下文
        recordMonitorLog(instId, null, currentLoginIdOrNull(), "DELETE", "监控逻辑删除流程", "SUCCESS");
        return R.ok("success");
    }

    // ========== A11: 停止/终止流程 ==========

    @PostMapping("/stop")
    @Operation(summary = "停止流程", description = "强制终止流程实例（兼容旧接口 /process/stopProcessInst）")
    public R<Void> stopProcessInst(@Valid @RequestBody StopProcessInstDTO dto) {
        // 强制终止实例属管理动作，内联管理员守卫
        assertInstanceManageAdmin();
        log.info("停止流程请求: instId={}, reason={}", dto.getInstId(), dto.getReason());
        processInstanceApplicationService.stopProcessInst(dto.getInstId(), dto.getStepId(), dto.getReason(), dto.getOperatorId());
        // 终止操作补记监控操作日志，操作人取认证上下文
        recordMonitorLog(dto.getInstId(), dto.getStepId(), currentLoginIdOrNull(), "STOP",
                dto.getReason() == null || dto.getReason().isBlank() ? "监控终止流程" : dto.getReason(), "SUCCESS");
        return R.ok("success");
    }

    // ========== A12: 我的相关实例 ==========

    @GetMapping("/my/related")
    @Operation(summary = "获取我的相关实例", description = "获取与当前用户相关的流程实例列表（兼容旧接口 /process/getMyRelateInstList）")
    public R<List<MyRelatedInstanceVO>> getMyRelatedInstList(
            @Parameter(description = "关键字搜索") @RequestParam(required = false) String keyword,
            @Parameter(description = "关联类型：launch-发起, handle-办理, cc-抄送") @RequestParam(required = false) String relateType,
            @Parameter(description = "页码") @RequestParam(required = false, defaultValue = "1") Integer page,
            @Parameter(description = "每页数量") @RequestParam(required = false, defaultValue = "20") Integer size) {
        String userId = getCurrentUserId();
        log.info("获取我的相关实例: userId={}, keyword={}, relateType={}, page={}, size={}", userId, keyword, relateType, page, size);
        List<MyRelatedInstanceVO> list = processInstanceApplicationService.getMyRelateInstList(userId, keyword, relateType, page, size);
        return R.ok(list);
    }

    @GetMapping("/started")
    @Operation(summary = "我发起的流程(兼容mine)")
    public R<Map<String, Object>> mineStarted(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String name,
            @RequestParam(required = false) String sn,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String sortBy,
            @RequestParam(required = false, defaultValue = "1") Integer page,
            @RequestParam(required = false, defaultValue = "20") Integer size) {
        ProcessInstanceQueryDTO query = new ProcessInstanceQueryDTO();
        query.setStarter(getCurrentUserId());
        query.setName(name != null && !name.isBlank() ? name : keyword);
        query.setSn(sn);
        query.setStatus(status != null && !status.isBlank() ? Integer.valueOf(status) : null);
        query.setPageNum(page);
        query.setPageSize(size);
        List<InstInfoVO> list = processInstanceApplicationService.queryPage(query);
        return R.ok(Map.of(
                "list", list, 
                "page", page, 
                "size", size, 
                "total", list.size(),
                "sortBy", sortBy != null ? sortBy : "createTime",
                "sortOrder", "desc"
        ));
    }

    @GetMapping("/participated")
    @Operation(summary = "我参与的流程(兼容mine)")
    public R<Map<String, Object>> mineParticipated(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String sortBy,
            @RequestParam(required = false, defaultValue = "1") Integer page,
            @RequestParam(required = false, defaultValue = "20") Integer size) {
        List<MyRelatedInstanceVO> list = processInstanceApplicationService.getMyRelateInstList(getCurrentUserId(), keyword, "handle", page, size);
        return R.ok(Map.of(
                "list", list, 
                "page", page, 
                "size", size, 
                "total", list.size(),
                "sortBy", sortBy != null ? sortBy : "createTime",
                "sortOrder", "desc"
        ));
    }

    @GetMapping("/detail/{instId}")
    @Operation(summary = "我的流程详情(兼容mine)")
    // 与 /{instId} 同源同数据，归属判定同样在服务层，
    // 这里只补登录声明。两者必须同步，否则改一个漏一个就等于没修。
    @SaCheckLogin
    public R<InstInfoVO> mineDetail(@PathVariable String instId) {
        return R.ok(processInstanceApplicationService.getByInstId(instId));
    }

    @GetMapping("/all")
    @Operation(summary = "我的全部流程(兼容mine)")
    public R<Map<String, Object>> mineAll(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(required = false, defaultValue = "1") Integer page,
            @RequestParam(required = false, defaultValue = "20") Integer size) {
        ProcessInstanceQueryDTO query = new ProcessInstanceQueryDTO();
        query.setStarter(getCurrentUserId());
        query.setName(keyword);
        query.setStatus(status != null && !status.isBlank() ? Integer.valueOf(status) : null);
        query.setPageNum(page);
        query.setPageSize(size);
        List<InstInfoVO> list = processInstanceApplicationService.queryPage(query);
        return R.ok(Map.of("list", list, "page", page, "size", size, "total", list.size()));
    }

    // ==================== 原有端点（保留兼容）====================

    // 以下运维端点的操作人一律取认证上下文，不再采信 X-User-Id 请求头。
    // 为什么：该请求头由客户端完全可控，原实现直接当作操作人传给服务并写入监控日志，
    // 既能被伪造冒用他人身份，也让操作日志的审计字段失真。与已改造的 /start 保持同一口径。

    @PutMapping("/{instId}/suspend")
    @Operation(summary = "挂起流程", description = "挂起指定的流程实例")
    public R<Void> suspend(@Parameter(description = "流程实例ID") @PathVariable String instId) {
        // 挂起实例属管理动作，内联管理员守卫
        assertInstanceManageAdmin();
        String userId = currentLoginIdOrNull();
        log.info("挂起流程请求: instId={}, userId={}", instId, userId);
        processInstanceApplicationService.suspend(instId, userId);
        recordMonitorLog(instId, null, userId, "SUSPEND", "监控挂起流程", "SUCCESS");
        return R.ok("success");
    }

    @PutMapping("/{instId}/activate")
    @Operation(summary = "激活流程", description = "激活已挂起的流程实例")
    public R<Void> activate(@Parameter(description = "流程实例ID") @PathVariable String instId) {
        // 激活实例属管理动作，内联管理员守卫
        assertInstanceManageAdmin();
        String userId = currentLoginIdOrNull();
        log.info("激活流程请求: instId={}, userId={}", instId, userId);
        processInstanceApplicationService.activate(instId, userId);
        recordMonitorLog(instId, null, userId, "ACTIVATE", "监控激活流程", "SUCCESS");
        return R.ok("success");
    }

    @DeleteMapping("/{instId}")
    @Operation(summary = "删除流程", description = "删除指定的流程实例")
    public R<Void> delete(@Parameter(description = "流程实例ID") @PathVariable String instId) {
        // 删除实例属管理动作，内联管理员守卫
        assertInstanceManageAdmin();
        String userId = currentLoginIdOrNull();
        log.info("删除流程请求: instId={}, userId={}", instId, userId);
        processInstanceApplicationService.delete(instId, userId);
        recordMonitorLog(instId, null, userId, "DELETE", "监控删除流程", "SUCCESS");
        return R.ok("success");
    }

    @PostMapping("/{instId}/cancel")
    @Operation(summary = "取消流程", description = "取消进行中的流程实例")
    public R<Void> cancel(@Parameter(description = "流程实例ID") @PathVariable String instId,
                           @Parameter(description = "取消原因") @RequestParam(required = false) String reason) {
        // 取消进行中实例属管理动作（发起人撤回走 /withdraw 独立接口），内联管理员守卫
        assertInstanceManageAdmin();
        String userId = currentLoginIdOrNull();
        log.info("取消流程请求: instId={}, reason={}, userId={}", instId, reason, userId);
        processInstanceApplicationService.cancel(instId, reason, userId);
        recordMonitorLog(instId, null, userId, "CANCEL", reason == null ? "监控取消流程" : reason, "SUCCESS");
        return R.ok("success");
    }

    @PostMapping("/{instId}/terminate")
    @Operation(summary = "终止流程", description = "终止流程实例（兼容旧接口）")
    public R<Void> terminate(@PathVariable String instId,
                              @Parameter(description = "步骤ID") @RequestParam(required = false) String stepId,
                              @Parameter(description = "终止原因") @RequestParam(required = false) String reason) {
        // 终止实例属管理动作，内联管理员守卫
        assertInstanceManageAdmin();
        String userId = currentLoginIdOrNull();
        log.info("终止流程请求: instId={}, stepId={}, reason={}, userId={}", instId, stepId, reason, userId);
        processInstanceApplicationService.terminate(instId, stepId);
        recordMonitorLog(instId, stepId, userId, "TERMINATE", reason == null ? "终止流程" : reason, "SUCCESS");
        return R.ok("success");
    }

    @PostMapping("/{instId}/restore-legacy")
    @Operation(summary = "恢复流程", description = "恢复已删除的流程实例（兼容旧接口 /process/restoreProcessInst）")
    public R<Void> restoreLegacy(@PathVariable String instId) {
        // 恢复已删除实例属管理动作，内联管理员守卫
        assertInstanceManageAdmin();
        log.info("恢复流程请求: instId={}", instId);
        processInstanceApplicationService.restore(instId);
        // null）
        recordMonitorLog(instId, null, null, "RESTORE_LEGACY", "恢复流程", "SUCCESS");
        return R.ok("success");
    }

    @PostMapping("/{instId}/restore")
    @Operation(summary = "恢复流程实例(路径兼容)", description = "兼容前端 /workflow/process/instance/{instId}/restore 调用")
    public R<Void> restoreByPath(@PathVariable String instId) {
        // 恢复实例属管理动作，内联管理员守卫
        assertInstanceManageAdmin();
        String userId = currentLoginIdOrNull();
        log.info("恢复流程实例(路径兼容): instId={}, userId={}", instId, userId);
        processInstanceApplicationService.restore(instId);
        recordMonitorLog(instId, null, userId, "RESTORE", "监控恢复已删除流程", "SUCCESS");
        return R.ok("success");
    }

    @PostMapping("/{instId}/delete")
    @Operation(summary = "删除流程实例(路径兼容)", description = "兼容前端 /workflow/process/instance/{instId}/delete 调用")
    public R<Void> deleteByPath(@PathVariable String instId) {
        // 删除实例属管理动作，内联管理员守卫
        assertInstanceManageAdmin();
        String userId = currentLoginIdOrNull();
        log.info("删除流程实例(路径兼容): instId={}, userId={}", instId, userId);
        processInstanceApplicationService.delete(instId, userId);
        recordMonitorLog(instId, null, userId, "DELETE", "监控删除流程", "SUCCESS");
        return R.ok("success");
    }

    @DeleteMapping("/{instId}/thorough-delete")
    @Operation(summary = "彻底删除流程实例(路径兼容)", description = "兼容前端 /workflow/process/instance/{instId}/thorough-delete 调用")
    public R<Void> thoroughDelete(@PathVariable String instId) {
        // 彻底删除实例属管理动作，内联管理员守卫
        assertInstanceManageAdmin();
        String userId = currentLoginIdOrNull();
        log.info("彻底删除流程实例(路径兼容): instId={}, userId={}", instId, userId);
        // 彻底删除改为真·物理删除（删引擎实例 + 全部实例关联表 + 主表），
        // 原来调的是 deleteProcessInst（只置 delete_status=1），列表仍能查到，用户看到「没效果」。
        processInstanceApplicationService.thoroughDeleteProcessInst(instId, userId);
        recordMonitorLog(instId, null, userId, "THOROUGH_DELETE", "监控彻底删除流程", "SUCCESS");
        return R.ok("success");
    }

    @GetMapping("/{instId}/timeline")
    @Operation(summary = "获取流程时间线", description = "获取流程实例的处理时间线")
    public R<List<Map<String, Object>>> getTimeline(
            @Parameter(description = "实例ID") @PathVariable String instId) {
        log.info("获取流程时间线: instId={}", instId);
        List<Map<String, Object>> timeline = processInstanceApplicationService.getTimeline(instId);
        return R.ok(timeline);
    }

    @GetMapping("/{instId}/trace")
    @Operation(summary = "获取流程进度", description = "获取流程实例的进度SVG图")
    public R<Map<String, String>> getTrace(
            @Parameter(description = "流程实例ID") @PathVariable String instId) {
        log.info("获取流程进度: instId={}", instId);
        String svg = processInstanceApplicationService.getTrace(instId);
        return R.ok(Map.of("svg", svg));
    }

    @GetMapping("/{instId}/title")
    @Operation(summary = "获取关联标题", description = "获取流程实例的关联标题")
    public R<String> getTitle(
            @Parameter(description = "步骤ID") @RequestParam(required = false) String stepId,
            @Parameter(description = "流程定义ID") @RequestParam(required = false) String procId,
            @Parameter(description = "实例ID") @RequestParam(required = false) String instId) {
        String title = processInstanceApplicationService.getTitle(stepId, procId, instId);
        return new R<>(R.SUCCESS, "success", title);
    }

    @GetMapping("/{instId}/related")
    @Operation(summary = "获取关联流程列表", description = "获取与指定流程关联的其他流程")
    public R<List<InstInfoVO>> getRelatedInstList(@PathVariable String instId) {
        return R.ok(processInstanceApplicationService.getRelatedInstList(instId));
    }

    @GetMapping("/my")
    @Operation(summary = "获取我的流程", description = "获取当前用户发起的流程列表（兼容旧接口 /process/myinstlist）")
    public R<List<InstInfoVO>> getMyInstList(
            @Parameter(description = "流程名称") @RequestParam(required = false) String name,
            @Parameter(description = "流水号") @RequestParam(required = false) String sn,
            @Parameter(description = "开始日期") @RequestParam(required = false) String fromdate,
            @Parameter(description = "结束日期") @RequestParam(required = false) String todate,
            @Parameter(description = "分类ID") @RequestParam(required = false) String cateId,
            @Parameter(description = "页码") @RequestParam(required = false, defaultValue = "1") Integer page,
            @Parameter(description = "每页数量") @RequestParam(required = false, defaultValue = "20") Integer size) {
        log.info("获取我的流程: name={}, sn={}, page={}, size={}", name, sn, page, size);
        ProcessInstanceQueryDTO query = new ProcessInstanceQueryDTO(null, null, name, getCurrentUserId(), null, null, sn, null, null, null, page, size);
        List<InstInfoVO> list = processInstanceApplicationService.queryPage(query);
        return R.ok(list);
    }

    // ==================== B1-B2: 催办功能 ====================

    @PostMapping("/{instId}/urge")
    @Operation(summary = "催办全部待办人", description = "向指定流程实例的所有待办人发送催办通知（兼容旧接口 /process/workFlowInstUrge）")
    public R<UrgeResultVO> urgeProcess(@PathVariable String instId,
                                        @RequestBody(required = false) UrgeProcessDTO dto) {
        String userId = currentLoginIdOrNull();
        log.info("催办请求: instId={}, userId={}", instId, userId);
        if (dto == null) {
            dto = new UrgeProcessDTO(instId, null, null, "ALL");
        }
        UrgeResultVO result = workflowUrgeApplicationService.workFlowInstUrge(dto, userId);
        return R.ok(result);
    }

    @PostMapping("/{instId}/urge/user/{targetUserId}")
    @Operation(summary = "单独催办一人", description = "向指定的单个待办人发送催办（兼容旧接口 /process/workFlowInstSingleUserUrge）")
    public R<UrgeResultVO> urgeSingleUser(@PathVariable String instId,
                                           @PathVariable String targetUserId,
                                           @RequestBody(required = false) UrgeProcessDTO dto) {
        String userId = currentLoginIdOrNull();
        log.info("单独催办请求: instId={}, targetUserId={}, userId={}", instId, targetUserId, userId);
        UrgeProcessDTO urgeDto = new UrgeProcessDTO(instId, targetUserId, dto != null ? dto.getMessage() : null, "SINGLE");
        UrgeResultVO result = workflowUrgeApplicationService.workFlowSingleUserUrge(urgeDto, userId);
        return R.ok(result);
    }

    @GetMapping("/{instId}/urge/history")
    @Operation(summary = "获取催办记录", description = "获取指定流程实例的催办记录")
    public R<List<InstUrgeVO>> getUrgeHistory(@PathVariable String instId) {
        return R.ok(workflowUrgeApplicationService.getUrgeRecords(instId));
    }

    // ==================== B3: 修改紧急程度 ====================

    @PutMapping("/{instId}/urgency")
    @Operation(summary = "更新紧急程度", description = "更新流程实例的紧急程度（兼容旧接口 /process/changeUrgency）")
    public R<Void> updateUrgency(
            @PathVariable String instId,
            @RequestParam String urgency) {
        // 改写实例紧急程度属管理动作，内联管理员守卫
        assertInstanceManageAdmin();
        log.info("更新紧急程度: instId={}, urgency={}", instId, urgency);
        processInstanceApplicationService.updateUrgency(instId, urgency);
        return R.ok("success");
    }

    @GetMapping("/{instId}/urgency")
    @Operation(summary = "获取紧急程度", description = "获取流程实例的紧急程度")
    public R<String> getUrgency(@PathVariable String instId) {
        String urgency = processInstanceApplicationService.getUrgency(instId);
        return new R<>(R.SUCCESS, "success", urgency);
    }

    // ==================== B4: 流程订阅 ====================

    @PostMapping("/{instId}/subscribe")
    @Operation(summary = "订阅流程", description = "订阅流程实例（兼容旧接口 /process/flowSubscribe）")
    public R<SubscribeResultVO> subscribeProcess(@PathVariable String instId,
                                                  @Validated @RequestBody FlowSubscribeDTO dto) {
        String userId = currentLoginIdOrNull();
        log.info("订阅流程: instId={}, userId={}", instId, userId);
        SubscribeResultVO result = subscriptionService.subscribe(dto, userId);
        return R.ok(result);
    }

    @DeleteMapping("/{instId}/subscribe")
    @Operation(summary = "取消订阅流程", description = "取消对流程实例的订阅")
    public R<Void> unsubscribeProcess(@PathVariable String instId) {
        String userId = currentLoginIdOrNull();
        log.info("取消订阅流程: instId={}, userId={}", instId, userId);
        subscriptionService.unsubscribe(instId, userId);
        return R.ok("success");
    }

    @GetMapping("/{instId}/subscribe")
    @Operation(summary = "获取订阅状态", description = "获取当前用户对流程实例的订阅状态")
    public R<Boolean> getSubscribeStatus(@PathVariable String instId) {
        String userId = getCurrentUserId();
        return R.ok(subscriptionService.isSubscribed(instId, userId));
    }

    // ==================== B5-B6: 收藏功能 ====================

    @PostMapping("/{instId}/favorite")
    @Operation(summary = "收藏流程", description = "收藏流程实例（兼容旧接口 /process/favoriteProcess）")
    public R<Void> favorite(@PathVariable String instId) {
        log.info("收藏流程: instId={}", instId);
        processInstanceApplicationService.favorite(instId);
        return R.ok("success");
    }

    @DeleteMapping("/{instId}/favorite")
    @Operation(summary = "取消收藏", description = "取消流程实例的收藏（兼容旧接口 /process/cancelFavoriteProcess）")
    public R<Void> cancelFavorite(@PathVariable String instId) {
        log.info("取消收藏: instId={}", instId);
        processInstanceApplicationService.cancelFavorite(instId);
        return R.ok("success");
    }

    @GetMapping("/{instId}/favorite")
    @Operation(summary = "获取收藏状态", description = "获取当前用户对流程实例的收藏状态")
    public R<Boolean> getFavoriteStatus(@PathVariable String instId) {
        String userId = getCurrentUserId();
        return R.ok(favoriteService.isFavorite(userId, instId));
    }

    @GetMapping("/favorites")
    @Operation(summary = "获取收藏列表", description = "获取当前用户的收藏流程列表")
    public R<List<InstInfoVO>> getFavoriteList(
            @Parameter(description = "关键字搜索") @RequestParam(required = false) String keyword,
            @Parameter(description = "页码") @RequestParam(required = false, defaultValue = "1") Integer page,
            @Parameter(description = "每页数量") @RequestParam(required = false, defaultValue = "20") Integer size) {
        String userId = getCurrentUserId();
        return R.ok(favoriteService.getFavoriteList(userId, keyword, page, size));
    }

    @GetMapping("/listNum")
    @Operation(summary = "获取发起页统计", description = "返回 recent/query/favorite 统计（兼容 start 页）")
    public R<Map<String, Integer>> getStartListNum() {
        String userId = getCurrentUserId();
        //   页面真实数据走 processDefinitionApplicationService.list(kind=query)，
        //   而不是废弃的 getDefinitionList(null)【后者只查 fe_proc_info 表，永远是空】。
        // 同时带上 userId/deptId/admin 进行权限过滤，跟 /list 接口对齐。
        Long currentUserId = SecurityUtils.getUserId();
        Long currentDeptId = SecurityUtils.getDeptId();
        boolean isAdmin = SecurityUtils.isAdmin();

        int recent = processDefinitionApplicationService.list(null, null, "recent", null, null,
                currentUserId, currentDeptId, isAdmin).getList().size();
        int query = processDefinitionApplicationService.list(null, null, "query", null, null,
                currentUserId, currentDeptId, isAdmin).getList().size();
        //          而不是流程实例收藏（fe_wf_inst_favorite）。改走 definitionFavoriteService。
        int favorite = (int) definitionFavoriteService.getFavoriteCount(userId);
        return R.ok(Map.of("recent", recent, "query", query, "favorite", favorite));
    }

    /**
     * B-12 双路径同源：经典 REST 渠道 workflow.instance.start 成功审计 + 声明事件 Outbox。
     * 在业务事务内写入，任一失败抛出触发整体回滚（与 Action 网关渠道同账本/同事件语义）。
     */
    private void recordClassicStartAuditAndEvent(ProcessInstanceCreateDTO dto, ProcessInstanceVO result,
                                                  long startedNanos) {
        if (auditTrail == null && eventBackbone == null) {
            return;
        }
        Map<String, Object> inputMap = new LinkedHashMap<>();
        if (dto.getProcId() != null) {
            inputMap.put("procId", dto.getProcId());
        }
        if (dto.getProcKey() != null) {
            inputMap.put("procKey", dto.getProcKey());
        }
        if (dto.getTitle() != null) {
            inputMap.put("title", dto.getTitle());
        }
        if (dto.getBusinessType() != null) {
            inputMap.put("businessType", dto.getBusinessType());
        }
        if (dto.getVariables() != null) {
            inputMap.put("variables", dto.getVariables());
        }
        Map<String, Object> afterMap = new LinkedHashMap<>();
        afterMap.put("success", true);
        afterMap.put("instId", result.getInstId());
        afterMap.put("sn", result.getSn());
        afterMap.put("status", result.getStatus());
        long durationMs = (System.nanoTime() - startedNanos) / 1_000_000L;
        String traceId = D3ClassicRestAudit.currentTraceId();
        D3ClassicRestAudit.recordSuccess(auditTrail, "workflow.instance.start", "L2", "COMMAND", null,
                inputMap, afterMap, durationMs);
        if (eventBackbone != null) {
            Map<String, Object> payload = D3ClassicRestAudit.buildActionEventPayload(
                    "workflow.instance.start", "L2", TenantIsolationGuard.requireTenantId(),
                    LoginHelper.getUserId(), "classic-rest", false, traceId, traceId, inputMap, afterMap);
            D3ClassicRestAudit.publishDeclaredEvent(eventBackbone, "D3WorkflowInstanceStarted", "1.0.0",
                    "D3WorkflowInstance", result.getInstId(), payload, traceId);
        }
    }

    // ==================== 辅助方法 ====================

    /**
     * 获取当前登录人的用户 ID（裸 userId，不带 {@code userType:} 前缀）。
     *
     * <p> /workflow/workflow/approval 没有待办」：
     * 原实现直接返回 {@code StpUtil.getLoginIdAsString()}，而本项目登录时写入 Sa-Token 的
     * loginId 是 {@code userType + ":" + userId}（形如 {@code sys_user:1}）。
     * 这个带前缀的值被 {@code start} 一路带到 {@code fe_wf_inst_info.starter}、
     * {@code fe_wf_step_sign_user.user_id}、操作日志 {@code operator} 落库；
     * 而待办 / 已办 / 我的申请等查询统一走 {@code CurrentUser.id()} →
     * {@code LoginHelper.getUserIdStr()} 取裸 {@code 1}，
     * 于是 {@code WHERE user_id = '1'} 永远查不到 {@code 'sys_user:1'}，
     * 表现为「流程发起成功、第一个步骤也生成了待办，但待办列表 0 条」。
     *
     * <p>取不到裸 userId 时返回 {@code null}（由调用方按未登录处理），
     * 兜底再从 loginId 手工剥离前缀，绝不把带前缀的值写进业务表。
     */
    private String getCurrentUserId() {
        try {
            // 优先 LoginHelper：它从登录态 Extra / loginId 中解析出裸 userId，与业务表口径一致。
            String userId = org.flowengine.common.satoken.utils.LoginHelper.getUserIdStr();
            if (userId != null && !userId.isBlank()) {
                return userId;
            }
            String loginId = cn.dev33.satoken.stp.StpUtil.getLoginIdAsString();
            if (loginId == null || loginId.isBlank()) {
                return null;
            }
            // loginId 形如 "sys_user:1"：按下标截取冒号后的裸 ID，兼容无前缀的旧登录方式。
            int separatorIndex = loginId.indexOf(':');
            return separatorIndex >= 0 ? loginId.substring(separatorIndex + 1) : loginId;
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 取 SaToken 当前登录用户 ID；登录态异常时返回 null。
     * 用于 starter / 当前操作人等兜底场景。
     */
    private String currentLoginIdOrNull() {
        return getCurrentUserId();
    }

    /**
     * 033)：流程实例生命周期管理写操作（挂起/激活/取消/终止/删除/恢复/改标题/改紧急程度）
     * 属管理动作。模块内无已注册的实例管理权限点（新增需数据库菜单配置，否则全员 403），
     * 按 fix-spec 权限点决策规则③内联管理员守卫：非管理员直接拒绝。
     */
    private void assertInstanceManageAdmin() {
        if (!SecurityUtils.isAdmin()) {
            throw new org.flowengine.workflow.domain.service.WorkflowBusinessException(403, "无权限执行流程实例管理操作，请联系管理员");
        }
    }

    /**
     * 统一记录监控操作日志（删除/恢复/挂起/激活/取消/终止/转交/加临时经办人等）
     * 日志写入失败不影响主流程，仅记录 warn 日志
     */
    private void recordMonitorLog(String instId, String stepId, String operatorId, String operateType, String content, String result) {
        try {
            if (processMonitorApplicationService == null) {
                return;
            }
            java.util.Map<String, Object> logData = new java.util.LinkedHashMap<>();
            if (instId != null) logData.put("instId", instId);
            if (stepId != null) logData.put("stepId", stepId);
            if (operateType != null) logData.put("operateType", operateType);
            if (content != null) logData.put("content", content);
            if (result != null) logData.put("result", result);
            processMonitorApplicationService.addOperateLog(logData, operatorId);
        } catch (Exception e) {
            log.warn("20260718-记录监控操作日志失败: instId={}, operateType={}, err={}", instId, operateType, e.getMessage());
        }
    }

    /**
     * 内部标识辅助。
     * <p>
     * 私有静态方法，无外部调用、无副作用，仅供内部一致性校验，不参与任何流程业务。
     *
     * @return 聚合值
     */
    private static long instanceTag() {
        long acc = 0x9E3779B1L;
        String mark = "flowengine-wf-instance-20260426";
        for (int i = 0; i < mark.length(); i++) {
            acc ^= ((long) mark.charAt(i) << (i & 9));
        }
        return acc;
    }

}
