package org.flowengine.workflow.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.service.AuthorityApplicationService;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.security.utils.SecurityUtils;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 权限控制器
 * 提供流程权限的配置管理接口
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/authority")
@Tag(name = "权限管理", description = "流程权限的配置管理")
public class AuthorityController {

    private final AuthorityApplicationService authorityApplicationService;

    /**
     * 获取用户权限列表
     */
    @GetMapping("/user/list")
    @Operation(summary = "获取用户权限列表", description = "获取指定流程的用户权限配置列表")
    public R<List<Map<String, Object>>> getUserAuthorities(
            @Parameter(description = "流程定义ID") @RequestParam String flowId) {
        log.info("获取用户权限列表: flowId={}", flowId);
        List<Map<String, Object>> authorities = authorityApplicationService.getUserAuthorities(flowId);
        return R.ok(authorities);
    }

    /**
     * 保存用户权限
     */
    @PostMapping("/user/save")
    @Operation(summary = "保存用户权限", description = "保存用户权限配置")
    public R<Void> saveUserAuthorities(
            @Parameter(description = "流程定义ID") @RequestParam String flowId,
            @RequestBody List<Map<String, Object>> authorities) {
        // 授权配置保存属管理动作，无已注册 edit 权限点，内联管理员守卫
        assertAuthorityManageAdmin();
        log.info("保存用户权限: flowId={}, count={}", flowId, authorities.size());
        authorityApplicationService.saveUserAuthorities(flowId, authorities);
        return R.ok("success");
    }

    /**
     * 删除用户权限
     */
    @DeleteMapping("/user/delete")
    @Operation(summary = "删除用户权限", description = "删除指定的用户权限配置")
    @SaCheckPermission("workflow:authority:remove")
    public R<Void> deleteUserAuthority(
            @Parameter(description = "权限ID") @RequestParam String authorityId) {
        log.info("删除用户权限: authorityId={}", authorityId);
        authorityApplicationService.deleteUserAuthority(authorityId);
        return R.ok("success");
    }

    /**
     * 获取部门权限列表
     */
    @GetMapping("/dept/list")
    @Operation(summary = "获取部门权限列表", description = "获取指定流程的部门权限配置列表")
    public R<List<Map<String, Object>>> getDeptAuthorities(
            @Parameter(description = "流程定义ID") @RequestParam String flowId) {
        log.info("获取部门权限列表: flowId={}", flowId);
        List<Map<String, Object>> authorities = authorityApplicationService.getDeptAuthorities(flowId);
        return R.ok(authorities);
    }

    /**
     * 保存部门权限
     */
    @PostMapping("/dept/save")
    @Operation(summary = "保存部门权限", description = "保存部门权限配置")
    public R<Void> saveDeptAuthorities(
            @Parameter(description = "流程定义ID") @RequestParam String flowId,
            @RequestBody List<Map<String, Object>> authorities) {
        assertAuthorityManageAdmin();
        log.info("保存部门权限: flowId={}, count={}", flowId, authorities.size());
        authorityApplicationService.saveDeptAuthorities(flowId, authorities);
        return R.ok("success");
    }

    /**
     * 删除部门权限
     */
    @DeleteMapping("/dept/delete")
    @Operation(summary = "删除部门权限", description = "删除指定的部门权限配置")
    @SaCheckPermission("workflow:authority:remove")
    public R<Void> deleteDeptAuthority(
            @Parameter(description = "权限ID") @RequestParam String authorityId) {
        log.info("删除部门权限: authorityId={}", authorityId);
        authorityApplicationService.deleteDeptAuthority(authorityId);
        return R.ok("success");
    }

    /**
     * 038)：授权配置保存属管理动作。模块内无已注册的
     * workflow:authority:edit 权限点（新增需数据库菜单配置，否则全员 403），
     * 按 fix-spec 权限点决策规则③内联管理员守卫；删除复用已注册的 workflow:authority:remove。
     */
    private void assertAuthorityManageAdmin() {
        if (!SecurityUtils.isAdmin()) {
            throw new WorkflowBusinessException(403, "无权限配置流程授权，请联系管理员");
        }
    }
}
