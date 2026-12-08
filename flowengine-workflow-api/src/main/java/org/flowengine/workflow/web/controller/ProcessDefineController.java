package org.flowengine.workflow.web.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.dto.ProcessDefineCreateDTO;
import org.flowengine.workflow.application.workflow.dto.ProcessDefineQueryDTO;
import org.flowengine.workflow.application.workflow.dto.ProcessDefineUpdateDTO;
import org.flowengine.workflow.application.workflow.service.ProcessDefineApplicationService;
import org.flowengine.workflow.application.workflow.vo.ProcDefVO;
import org.flowengine.common.core.domain.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 流程定义控制器
 *
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/workflow/process/define")
@Tag(name = "流程定义管理", description = "流程定义相关接口")
@SaCheckLogin
public class ProcessDefineController {

    private final ProcessDefineApplicationService processDefineApplicationService;

    @PostMapping("/create")
    @Operation(summary = "创建流程定义", description = "创建一个新的流程定义")
    public R<Long> create(@Validated @RequestBody ProcessDefineCreateDTO dto) {
        // 创建/发布/禁用/删除流程定义属管理动作，无已注册权限点，内联管理员守卫
        assertDefineManageAdmin();
        String userId = getCurrentUserId();
        log.info("创建流程定义请求: procDefKey={}, userId={}", dto.getProcDefKey(), userId);
        Long id = processDefineApplicationService.create(dto, userId);
        return R.ok(id);
    }

    @PutMapping("/update")
    @Operation(summary = "更新流程定义", description = "流程定义相关接口")
    public R<Void> update(@Validated @RequestBody ProcessDefineUpdateDTO dto) {
        assertDefineManageAdmin();
        String userId = getCurrentUserId();
        log.info("更新流程定义请求: id={}, userId={}", dto.getId(), userId);
        processDefineApplicationService.update(dto, userId);
        return R.ok("success");
    }

    @GetMapping("/{id}")
    @Operation(summary = "根据ID获取流程定义详情", description = "根据ID获取流程定义详情")
    public R<ProcDefVO> getById(@Parameter(description = "流程定义ID") @PathVariable Long id) {
        return R.ok(processDefineApplicationService.getById(id));
    }

    @GetMapping("/key/{procDefKey}")
    @Operation(summary = "根据Key获取流程定义", description = "根据Key获取流程定义")
    public R<ProcDefVO> getByProcDefKey(
            @Parameter(description = "流程定义Key") @PathVariable String procDefKey) {
        return R.ok(processDefineApplicationService.getByProcDefKey(procDefKey));
    }

    @GetMapping("/page")
    @Operation(summary = "分页查询流程定义列表", description = "分页查询流程定义列表")
    public R<List<ProcDefVO>> queryPage(@Validated ProcessDefineQueryDTO query) {
        return R.ok(processDefineApplicationService.queryPage(query));
    }

    @GetMapping("/published")
    @Operation(summary = "获取所有已发布的流程定义", description = "获取所有已发布的流程定义")
    public R<List<ProcDefVO>> listPublished() {
        return R.ok(processDefineApplicationService.listPublished());
    }

    @PutMapping("/{id}/publish")
    @Operation(summary = "发布流程定义", description = "发布流程定义到Flowable引擎")
    public R<Void> publish(@Parameter(description = "流程定义ID") @PathVariable Long id) {
        assertDefineManageAdmin();
        String userId = getCurrentUserId();
        log.info("发布流程定义请求: id={}, userId={}", id, userId);
        processDefineApplicationService.publish(id, userId);
        return R.ok("success");
    }

    @PutMapping("/{id}/disable")
    @Operation(summary = "禁用流程定义", description = "禁用流程定义")
    public R<Void> disable(@Parameter(description = "流程定义ID") @PathVariable Long id) {
        assertDefineManageAdmin();
        String userId = getCurrentUserId();
        log.info("禁用流程定义请求: id={}, userId={}", id, userId);
        processDefineApplicationService.disable(id, userId);
        return R.ok("success");
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "删除流程定义", description = "删除流程定义")
    public R<Void> delete(@Parameter(description = "流程定义ID") @PathVariable Long id) {
        assertDefineManageAdmin();
        String userId = getCurrentUserId();
        log.info("删除流程定义请求: id={}, userId={}", id, userId);
        processDefineApplicationService.delete(id, userId);
        return R.ok("success");
    }

    /**
     * 取 SaToken 当前登录用户 ID；登录态异常时返回 null。
     * 为什么：原实现从 X-User-Id 请求头取操作人，该头由前端全局注入且客户端完全可控，
     * 可冒用他人身份创建/更新/发布/禁用/删除流程定义，也让 create_by、update_by 失真。
     */
    private String getCurrentUserId() {
        try {
            return cn.dev33.satoken.stp.StpUtil.getLoginIdAsString();
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 034)：流程定义创建/更新/发布/禁用/删除属管理动作。
     * 模块内无已注册的流程定义权限点（新增需数据库菜单配置，否则全员 403），
     * 按 fix-spec 权限点决策规则③内联管理员守卫。
     */
    private void assertDefineManageAdmin() {
        if (!org.flowengine.common.security.utils.SecurityUtils.isAdmin()) {
            throw new org.flowengine.workflow.domain.service.WorkflowBusinessException(403, "无权限执行流程定义管理操作，请联系管理员");
        }
    }
}
