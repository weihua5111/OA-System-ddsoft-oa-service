package org.flowengine.workflow.web.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.dto.AuthorityMatrixDTO;
import org.flowengine.workflow.application.workflow.dto.ProcessAuthorityDTO;
import org.flowengine.workflow.application.workflow.service.ProcessAuthorityService;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.security.utils.SecurityUtils;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 流程权限控制器 - 对应 flowsvc 的 ProcessAuthorityController
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping({"/process/authority", "/workflow/authority", "/workflow/workflow/authority"})
@Tag(name = "流程权限管理", description = "流程权限相关接口")
public class ProcessAuthorityController {

    private final ProcessAuthorityService processAuthorityService;

    @GetMapping("/list")
    @Operation(summary = "获取流程权限列表", description = "获取指定流程的所有权限(兼容前端definitionId和字符串authType)")
    public R<List<ProcessAuthorityDTO>> getAuthorityList(
            @RequestParam(required = false) String flowId,
            @RequestParam(required = false) String definitionId,
            @RequestParam(required = false) String authorityType,
            @RequestParam(required = false) Integer authorityTypeInt) {
        String resolvedFlowId = (flowId != null && !flowId.isBlank()) ? flowId : definitionId;
        if (resolvedFlowId == null || resolvedFlowId.isBlank()) {
            return R.fail("流程ID不能为空");
        }
        Integer resolvedAuthType = authorityTypeInt;
        if (resolvedAuthType == null && authorityType != null && !authorityType.isBlank()) {
            resolvedAuthType = convertAuthType(authorityType);
        }
        List<ProcessAuthorityDTO> list;
        if (resolvedAuthType != null) {
            list = processAuthorityService.getAuthorityByType(resolvedFlowId, resolvedAuthType);
        } else {
            list = processAuthorityService.getAuthorityByFlowId(resolvedFlowId);
        }
        return R.ok(list);
    }

    @GetMapping("/matrix")
    @Operation(summary = "获取权限矩阵（一次性返回四类权限，互不污染）")
    public R<AuthorityMatrixDTO> getAuthorityMatrix(
            @RequestParam(required = false) String flowId,
            @RequestParam(required = false) String modelId,
            @RequestParam(required = false) String authorityType) {
        String resolvedFlowId = flowId != null && !flowId.isBlank() ? flowId : modelId;
        if (resolvedFlowId == null || resolvedFlowId.isBlank()) {
            return R.fail("流程ID不能为空");
        }
        // 接受字符串（start/view/delete/super）或数字（1/2/3/4），内部统一转 Integer
        Integer authType = parseIntOrConvert(authorityType, null);
        if (authType == null) {
            authType = 1;
        }
        AuthorityMatrixDTO matrix = processAuthorityService.getAuthorityMatrix(resolvedFlowId, authType);
        return R.ok(matrix);
    }

    @PostMapping("/save")
    @Operation(summary = "保存流程权限", description = "保存流程的权限配置(兼容前端definitionId)")
    public R<Void> saveAuthority(@RequestBody Map<String, Object> body) {
        // 授权保存无已注册 edit 权限点，内联管理员守卫
        assertAuthorityManageAdmin();
        // 兼容前端传来的 definitionId / flowId / modelId
        String flowId = stringValue(body.get("flowId"),
                stringValue(body.get("modelId"),
                        stringValue(body.get("definitionId"), null)));
        if (flowId == null || flowId.isBlank()) {
            return R.fail("流程ID不能为空");
        }
        // authorityType 从请求体顶层取，注入到每个 item
        Integer defaultAuthType = parseIntOrConvert(body.get("authorityType"), body.get("authType"));
        List<ProcessAuthorityDTO> authorities = new ArrayList<>();
        Object list = body.get("authorities");
        if (list instanceof List<?> rawList) {
            for (Object item : rawList) {
                if (item instanceof Map<?, ?> rawMap) {
                    authorities.add(toAuthorityDTO(rawMap, defaultAuthType));
                }
            }
        }
        log.info("保存流程权限: flowId={}, authorityType={}, count={}", flowId, defaultAuthType, authorities.size());
        processAuthorityService.saveAuthority(flowId, authorities);
        return R.ok("success");
    }

    @PostMapping("/save-matrix")
    @Operation(summary = "保存权限矩阵(兼容)")
    public R<Void> saveMatrix(
            @RequestParam(required = false) String flowId,
            @RequestParam(required = false) String modelId,
            @RequestBody List<ProcessAuthorityDTO> authorities) {
        assertAuthorityManageAdmin();
        String resolvedFlowId = flowId != null && !flowId.isBlank() ? flowId : modelId;
        if (resolvedFlowId == null || resolvedFlowId.isBlank()) {
            return R.fail("流程ID不能为空");
        }
        processAuthorityService.saveAuthority(resolvedFlowId, authorities == null ? List.of() : authorities);
        return R.ok("success");
    }

    @PostMapping("/save-rules")
    @Operation(summary = "保存授权规则(兼容旧字段)")
    public R<Void> saveRules(@RequestBody Map<String, Object> body) {
        assertAuthorityManageAdmin();
        String flowId = stringValue(body.get("flowId"), stringValue(body.get("modelId"), null));
        if (flowId == null || flowId.isBlank()) {
            return R.fail("流程ID不能为空");
        }
        List<ProcessAuthorityDTO> rules = new ArrayList<>();
        Object list = body.get("rules");
        if (list == null) {
            list = body.get("authorities");
        }
        // authorityType 从请求体顶层取，注入到每个 item
        Integer defaultAuthType = parseIntOrConvert(body.get("authorityType"), body.get("authType"));
        if (list instanceof List<?> rawList) {
            for (Object item : rawList) {
                if (item instanceof Map<?, ?> rawMap) {
                    rules.add(toAuthorityDTO(rawMap, defaultAuthType));
                }
            }
        }
        processAuthorityService.saveAuthority(flowId, rules);
        return R.ok("success");
    }

    private ProcessAuthorityDTO toAuthorityDTO(Map<?, ?> rawMap, Integer defaultAuthType) {
        ProcessAuthorityDTO dto = new ProcessAuthorityDTO();
        // authorityId：优先取 authorityId，其次 id
        dto.setAuthorityId(stringValue(rawMap.get("authorityId"), stringValue(rawMap.get("id"), null)));
        // stepId：nodeId 或 stepId
        dto.setStepId(stringValue(rawMap.get("stepId"), stringValue(rawMap.get("nodeId"), null)));
        // authorityType：item 里有则用 item 的，否则用 body 顶层的默认类型
        Integer itemType = parseIntOrConvert(rawMap.get("authorityType"), rawMap.get("authType"));
        dto.setAuthorityType(itemType != null ? itemType : defaultAuthType);
        // 人员字段：优先用 userId/userName，其次 id/name（前端人员选择器用 id/name）
        dto.setUserId(stringValue(rawMap.get("userId"), stringValue(rawMap.get("userid"),
                stringValue(rawMap.get("id"), null))));
        dto.setUserName(stringValue(rawMap.get("userName"), stringValue(rawMap.get("username"),
                stringValue(rawMap.get("name"), null))));
        dto.setUserLoginName(stringValue(rawMap.get("userLoginName"), stringValue(rawMap.get("loginName"), null)));
        // 部门字段：优先用 deptId/deptName，其次 id/name（前端部门选择器用 id/name）
        dto.setDeptId(stringValue(rawMap.get("deptId"), stringValue(rawMap.get("deptid"),
                stringValue(rawMap.get("id"), null))));
        dto.setDeptName(stringValue(rawMap.get("deptName"), stringValue(rawMap.get("deptname"),
                stringValue(rawMap.get("name"), null))));
        // 岗位字段
        dto.setPostId(stringValue(rawMap.get("postId"), stringValue(rawMap.get("postid"),
                stringValue(rawMap.get("id"), null))));
        dto.setPostName(stringValue(rawMap.get("postName"), stringValue(rawMap.get("postname"),
                stringValue(rawMap.get("name"), null))));
        // 角色字段
        dto.setRoleId(stringValue(rawMap.get("roleId"), stringValue(rawMap.get("roleid"),
                stringValue(rawMap.get("id"), null))));
        dto.setRoleName(stringValue(rawMap.get("roleName"), stringValue(rawMap.get("rolename"),
                stringValue(rawMap.get("name"), null))));
        // 表达式
        dto.setExpression(stringValue(rawMap.get("expression"), stringValue(rawMap.get("expr"), null)));
        return dto;
    }

    private Integer parseIntOrConvert(Object value, Object fallback) {
        Object resolved = value != null ? value : fallback;
        if (resolved == null || resolved.toString().isBlank()) {
            return null;
        }
        String str = resolved.toString().trim();
        try {
            return Integer.parseInt(str);
        } catch (NumberFormatException e) {
            return convertAuthType(str);
        }
    }

    private Integer parseInt(Object value, Object fallback) {
        Object resolved = value != null ? value : fallback;
        if (resolved == null || resolved.toString().isBlank()) {
            return null;
        }
        try {
            return Integer.parseInt(resolved.toString());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String stringValue(Object value, String fallback) {
        return value == null ? fallback : value.toString();
    }

    @DeleteMapping("/{authorityId}")
    @Operation(summary = "删除权限", description = "删除指定的权限记录")
    @SaCheckPermission("workflow:authority:remove")
    public R<Void> deleteAuthority(
            @Parameter(description = "权限ID") @PathVariable String authorityId) {
        processAuthorityService.deleteAuthority(authorityId);
        return R.ok("success");
    }

    @PostMapping("/batch-delete")
    @Operation(summary = "批量删除权限", description = "批量删除权限记录")
    @SaCheckPermission("workflow:authority:remove")
    public R<Void> batchDeleteAuthority(@RequestBody List<String> authorityIds) {
        processAuthorityService.batchDeleteAuthority(authorityIds);
        return R.ok("success");
    }

    @PostMapping("/delete-all")
    @Operation(summary = "清空指定类型的全部权限", description = "按 flowId + authorityType 清空该类型下所有权限（用户/部门/岗位/角色全清）")
    @SaCheckPermission("workflow:authority:remove")
    public R<Void> deleteAllByType(@RequestBody Map<String, Object> body) {
        String flowId = stringValue(body.get("flowId"), null);
        String authTypeStr = stringValue(body.get("authorityType"), null);
        if (flowId == null || flowId.isBlank()) {
            return R.fail("流程ID不能为空");
        }
        // authorityType 为空时默认 1（发起权限），与前端默认 start 对齐
        Integer authType = parseIntOrConvert(authTypeStr, null);
        if (authType == null) {
            authType = 1;
        }
        log.info("清空权限: flowId={}, authorityType={}", flowId, authType);
        processAuthorityService.deleteByFlowIdAndType(flowId, authType);
        return R.ok("success");
    }

    @PostMapping("/delete-all-users")
    @Operation(summary = "清空人员权限")
    @SaCheckPermission("workflow:authority:remove")
    public R<Void> deleteAllUsers(@RequestBody Map<String, Object> body) {
        String flowId = stringValue(body.get("flowId"), null);
        String authTypeStr = stringValue(body.get("authorityType"), null);
        if (flowId == null || flowId.isBlank()) return R.fail("流程ID不能为空");
        Integer authType = parseIntOrConvert(authTypeStr, null);
        if (authType == null) authType = 1;
        processAuthorityService.deleteUserByFlowIdAndType(flowId, authType);
        return R.ok("success");
    }

    @PostMapping("/delete-all-depts")
    @Operation(summary = "清空部门权限")
    @SaCheckPermission("workflow:authority:remove")
    public R<Void> deleteAllDepts(@RequestBody Map<String, Object> body) {
        String flowId = stringValue(body.get("flowId"), null);
        String authTypeStr = stringValue(body.get("authorityType"), null);
        if (flowId == null || flowId.isBlank()) return R.fail("流程ID不能为空");
        Integer authType = parseIntOrConvert(authTypeStr, null);
        if (authType == null) authType = 1;
        processAuthorityService.deleteDeptByFlowIdAndType(flowId, authType);
        return R.ok("success");
    }

    @PostMapping("/delete-all-posts")
    @Operation(summary = "清空岗位权限")
    @SaCheckPermission("workflow:authority:remove")
    public R<Void> deleteAllPosts(@RequestBody Map<String, Object> body) {
        String flowId = stringValue(body.get("flowId"), null);
        String authTypeStr = stringValue(body.get("authorityType"), null);
        if (flowId == null || flowId.isBlank()) return R.fail("流程ID不能为空");
        Integer authType = parseIntOrConvert(authTypeStr, null);
        if (authType == null) authType = 1;
        processAuthorityService.deletePostByFlowIdAndType(flowId, authType);
        return R.ok("success");
    }

    @PostMapping("/delete-all-roles")
    @Operation(summary = "清空角色权限")
    @SaCheckPermission("workflow:authority:remove")
    public R<Void> deleteAllRoles(@RequestBody Map<String, Object> body) {
        String flowId = stringValue(body.get("flowId"), null);
        String authTypeStr = stringValue(body.get("authorityType"), null);
        if (flowId == null || flowId.isBlank()) return R.fail("流程ID不能为空");
        Integer authType = parseIntOrConvert(authTypeStr, null);
        if (authType == null) authType = 1;
        processAuthorityService.deleteRoleByFlowIdAndType(flowId, authType);
        return R.ok("success");
    }

    @PostMapping("/delete-one")
    @Operation(summary = "删除一条权限（按flowId+类型+关联ID精确删除）")
    @SaCheckPermission("workflow:authority:remove")
    public R<Void> deleteOne(@RequestBody Map<String, Object> body) {
        String flowId = stringValue(body.get("flowId"), null);
        String authTypeStr = stringValue(body.get("authorityType"), null);
        String userId = stringValue(body.get("userId"), null);
        String deptId = stringValue(body.get("deptId"), null);
        String postId = stringValue(body.get("postId"), null);
        String roleId = stringValue(body.get("roleId"), null);
        if (flowId == null || flowId.isBlank()) {
            return R.fail("流程ID不能为空");
        }
        // authorityType 为空时默认 1
        Integer authType = parseIntOrConvert(authTypeStr, null);
        if (authType == null) {
            authType = 1;
        }
        if (userId != null && !userId.isBlank()) {
            processAuthorityService.deleteProcessUserAuthority(flowId, userId, authType);
        } else if (deptId != null && !deptId.isBlank()) {
            processAuthorityService.deleteProcessDeptAuthority(flowId, deptId, authType);
        } else if (postId != null && !postId.isBlank()) {
            processAuthorityService.deleteProcessPostAuthority(flowId, postId, authType);
        } else if (roleId != null && !roleId.isBlank()) {
            processAuthorityService.deleteProcessRoleAuthority(flowId, roleId, authType);
        } else {
            return R.fail("缺少 userId/deptId/postId/roleId");
        }
        return R.ok("success");
    }

    @GetMapping("/check-start")
    @Operation(summary = "检查发起权限", description = "检查用户是否有发起该流程的权限")
    public R<Boolean> checkStartAuthority(
            @Parameter(description = "流程ID") @RequestParam String flowId,
            @Parameter(description = "用户ID") @RequestParam String userId) {
        boolean hasAuth = processAuthorityService.hasStartAuthority(flowId, userId);
        return R.ok(hasAuth);
    }

    @GetMapping("/check-handle")
    @Operation(summary = "检查办理权限", description = "检查用户是否有办理该步骤的权限")
    @SaCheckPermission("workflow:authority:query")
    public R<Boolean> checkHandleAuthority(
            @Parameter(description = "步骤ID") @RequestParam String stepId,
            @Parameter(description = "用户ID") @RequestParam String userId) {
        boolean hasAuth = processAuthorityService.hasHandleAuthority(stepId, userId);
        return R.ok(hasAuth);
    }

    @DeleteMapping("/delete-all-user")
    @Operation(summary = "删除所有用户权限", description = "删除指定流程的所有用户权限")
    @SaCheckPermission("workflow:authority:remove")
    public R<Integer> deleteAllProcessUserAuthority(
            @Parameter(description = "流程ID") @RequestParam String flowId) {
        log.info("删除流程所有用户权限: flowId={}", flowId);
        int count = processAuthorityService.deleteAllProcessUserAuthority(flowId);
        return R.ok(count);
    }

    @DeleteMapping("/delete-all-dept")
    @Operation(summary = "删除所有部门权限", description = "删除指定流程的所有部门权限")
    @SaCheckPermission("workflow:authority:remove")
    public R<Integer> deleteAllProcessDeptAuthority(
            @Parameter(description = "流程ID") @RequestParam String flowId) {
        log.info("删除流程所有部门权限: flowId={}", flowId);
        int count = processAuthorityService.deleteAllProcessDeptAuthority(flowId);
        return R.ok(count);
    }

    // ==================== 兼容jiusys接口（完全对齐jiusysProcessAuthorityController） ====================

    /**
     * 保存用户权限（对齐jiusyssaveProcessUserAuthority）
     * 
     * 对齐说明：
     * 1. 接口路径：POST /process/authority/saveProcessUserAuthority
     * 2. 参数格式：RequestBody包含modelId、authType、dataList
     * 3. 业务逻辑：先删除该流程该类型的所有用户权限，再逐个插入新权限（插入前检查去重）
     * 4. 返回格式：R包装的Result对象，success字段表示成功/失败
     * 5. 异常处理：使用FormDesignResponseInfoUtils错误码
     */
    @PostMapping("/saveProcessUserAuthority")
    @Operation(summary = "保存用户权限(兼容)", description = "对齐jiusys /process/authority/saveProcessUserAuthority")
    public R<Void> saveProcessUserAuthority(@RequestBody Map<String, Object> body) {
        assertAuthorityManageAdmin();
        log.info("【权限保存-saveProcessUserAuthority入口】body={}", body);
        try {
            Object modelIdObj = body.get("modelId");
            String modelId = modelIdObj == null ? null : modelIdObj.toString();
            String authType = (String) body.get("authType");
            Object dataListObj = body.get("dataList");
            int dataListSize = dataListObj instanceof java.util.List ? ((java.util.List<?>) dataListObj).size() : 0;
            log.info("【权限保存-saveProcessUserAuthority】modelId={}({}), authType={}, dataList size={}",
                    modelId, modelId == null ? "null" : modelId.getClass().getSimpleName(), authType, dataListSize);

            @SuppressWarnings("unchecked")
            List<Map<String, Object>> dataListRaw = (List<Map<String, Object>>) body.get("dataList");
            // dataListRaw 中每条 item 的 value 可能是 String 也可能是 Number（id 是数字类型时）
            // 统一转为 String，避免 service 层 map.get("id") 返回 Integer 时强转 String 抛 ClassCastException
            List<Map<String, String>> dataList = dataListRaw == null ? new java.util.ArrayList<>() : dataListRaw.stream()
                    .map(ProcessAuthorityController::coerceMapToString)
                    .collect(java.util.stream.Collectors.toList());

            Integer authorityType = convertAuthType(authType);
            log.info("【权限保存-saveProcessUserAuthority】调用 service, modelId={}, authorityType={}, dataList size={}",
                    modelId, authorityType, dataList.size());
            processAuthorityService.saveProcessUserAuthority(modelId, authorityType, dataList);
            log.info("【权限保存-saveProcessUserAuthority】service 执行完成, modelId={}, authorityType={}", modelId, authorityType);

            return R.ok("success");
        } catch (Exception e) {
            log.error("保存用户权限失败", e);
            return R.fail("保存失败: " + e.getMessage());
        }
    }

    /**
     * 删除用户权限（对齐jiusysdeleteProcessUserAuthority）
     */
    @PostMapping("/deleteProcessUserAuthority")
    @Operation(summary = "删除用户权限(兼容)", description = "对齐jiusys /process/authority/deleteProcessUserAuthority")
    @SaCheckPermission("workflow:authority:remove")
    public R<Void> deleteProcessUserAuthority(@RequestBody Map<String, Object> body) {
        try {
            String modelId = stringValue(body.get("modelId"));
            String userId = stringValue(body.get("userId"));
            String authType = stringValue(body.get("authType"));

            Integer authorityType = convertAuthType(authType);
            processAuthorityService.deleteProcessUserAuthority(modelId, userId, authorityType);

            return R.ok("success");
        } catch (Exception e) {
            log.error("删除用户权限失败", e);
            return R.fail("删除失败: " + e.getMessage());
        }
    }

    /**
     * 删除所有用户权限（对齐jiusysdeleteAllProcessUserAuthority）
     */
    @PostMapping("/deleteAllProcessUserAuthority")
    @Operation(summary = "删除所有用户权限(兼容)", description = "对齐jiusys /process/authority/deleteAllProcessUserAuthority")
    @SaCheckPermission("workflow:authority:remove")
    public R<Void> deleteAllProcessUserAuthority(@RequestBody Map<String, Object> body) {
        try {
            String modelId = stringValue(body.get("modelId"));
            String authType = stringValue(body.get("authType"));

            Integer authorityType = convertAuthType(authType);
            processAuthorityService.deleteAllProcessUserAuthority(modelId, authorityType);

            return R.ok("success");
        } catch (Exception e) {
            log.error("删除所有用户权限失败", e);
            return R.fail("删除失败: " + e.getMessage());
        }
    }

    /**
     * 查询用户权限列表（对齐jiusysfindProcessUserAuthorityList）
     */
    @PostMapping("/findProcessUserAuthorityList")
    @Operation(summary = "查询用户权限列表(兼容)", description = "对齐jiusys /process/authority/findProcessUserAuthorityList")
    public R<List<ProcessAuthorityDTO>> findProcessUserAuthorityList(@RequestBody Map<String, Object> body) {
        log.info("【权限查询-findProcessUserAuthorityList入口】接收到请求 body={}", body);
        try {
            Object modelIdObj = body.get("modelId");
            String modelId = modelIdObj == null ? null : modelIdObj.toString();
            String authType = (String) body.get("authType");
            log.info("【权限查询-findProcessUserAuthorityList】解析后 modelId={}({}), authType={}",
                    modelId, modelId == null ? "null" : (modelId.getClass().getSimpleName()), authType);

            Integer authorityType = convertAuthType(authType);
            log.info("【权限查询-findProcessUserAuthorityList】调用 service, modelId={}, authorityType={}", modelId, authorityType);
            List<ProcessAuthorityDTO> list = processAuthorityService.findProcessUserAuthorityList(modelId, authorityType);
            log.info("【权限查询-findProcessUserAuthorityList】service 返回 {} 条记录, modelId={}, authorityType={}", list.size(), modelId, authorityType);

            if (list != null && !list.isEmpty()) {
                for (int i = 0; i < Math.min(list.size(), 5); i++) {
                    ProcessAuthorityDTO d = list.get(i);
                    log.info("【权限查询-findProcessUserAuthorityList】返回记录[{}]: authorityId={}, flowId={}, userId={}, userName={}",
                            i, d.getAuthorityId(), d.getFlowId(), d.getUserId(), d.getUserName());
                }
            } else {
                log.warn("【权限查询-findProcessUserAuthorityList】service 返回为空！modelId={}, authorityType={}", modelId, authorityType);
            }

            return R.ok(list);
        } catch (Exception e) {
            log.error("查询用户权限列表失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 保存部门权限（对齐jiusyssaveProcessDeptAuthority）
     */
    @PostMapping("/saveProcessDeptAuthority")
    @Operation(summary = "保存部门权限(兼容)", description = "对齐jiusys /process/authority/saveProcessDeptAuthority")
    public R<Void> saveProcessDeptAuthority(@RequestBody Map<String, Object> body) {
        assertAuthorityManageAdmin();
        try {
            Object modelIdObj = body.get("modelId");
            String modelId = modelIdObj == null ? null : modelIdObj.toString();
            String authType = (String) body.get("authType");
            log.info("【权限保存-saveProcessDeptAuthority】modelId={}({}), authType={}, dataList size={}",
                    modelId, modelId == null ? "null" : modelId.getClass().getSimpleName(),
                    authType,
                    body.get("dataList") instanceof java.util.List ? ((java.util.List<?>) body.get("dataList")).size() : 0);

            @SuppressWarnings("unchecked")
            List<Map<String, Object>> dataListRaw = (List<Map<String, Object>>) body.get("dataList");
            List<Map<String, String>> dataList = dataListRaw == null ? new java.util.ArrayList<>() : dataListRaw.stream()
                    .map(ProcessAuthorityController::coerceMapToString)
                    .collect(java.util.stream.Collectors.toList());

            Integer authorityType = convertAuthType(authType);
            log.info("【权限保存-saveProcessDeptAuthority】调用 service, modelId={}, authorityType={}, dataList size={}",
                    modelId, authorityType, dataList.size());
            processAuthorityService.saveProcessDeptAuthority(modelId, authorityType, dataList);
            log.info("【权限保存-saveProcessDeptAuthority】service 执行完成");

            return R.ok("success");
        } catch (Exception e) {
            log.error("保存部门权限失败", e);
            return R.fail("保存失败: " + e.getMessage());
        }
    }

    /**
     * 删除部门权限（对齐jiusysdeleteProcessDeptAuthority）
     */
    @PostMapping("/deleteProcessDeptAuthority")
    @Operation(summary = "删除部门权限(兼容)", description = "对齐jiusys /process/authority/deleteProcessDeptAuthority")
    @SaCheckPermission("workflow:authority:remove")
    public R<Void> deleteProcessDeptAuthority(@RequestBody Map<String, Object> body) {
        try {
            String modelId = stringValue(body.get("modelId"));
            String deptId = stringValue(body.get("deptId"));
            String authType = stringValue(body.get("authType"));

            Integer authorityType = convertAuthType(authType);
            processAuthorityService.deleteProcessDeptAuthority(modelId, deptId, authorityType);

            return R.ok("success");
        } catch (Exception e) {
            log.error("删除部门权限失败", e);
            return R.fail("删除失败: " + e.getMessage());
        }
    }

    /**
     * 删除所有部门权限（对齐jiusysdeleteAllProcessDeptAuthority）
     */
    @PostMapping("/deleteAllProcessDeptAuthority")
    @Operation(summary = "删除所有部门权限(兼容)", description = "对齐jiusys /process/authority/deleteAllProcessDeptAuthority")
    @SaCheckPermission("workflow:authority:remove")
    public R<Void> deleteAllProcessDeptAuthority(@RequestBody Map<String, Object> body) {
        try {
            String modelId = stringValue(body.get("modelId"));
            String authType = stringValue(body.get("authType"));

            Integer authorityType = convertAuthType(authType);
            processAuthorityService.deleteAllProcessDeptAuthority(modelId, authorityType);
            
            return R.ok("success");
        } catch (Exception e) {
            log.error("删除所有部门权限失败", e);
            return R.fail("删除失败: " + e.getMessage());
        }
    }

    /**
     * 查询部门权限列表（对齐jiusysfindProcessDeptAuthorityList）
     */
    @PostMapping("/findProcessDeptAuthorityList")
    @Operation(summary = "查询部门权限列表(兼容)", description = "对齐jiusys /process/authority/findProcessDeptAuthorityList")
    public R<List<ProcessAuthorityDTO>> findProcessDeptAuthorityList(@RequestBody Map<String, Object> body) {
        log.info("【权限查询-findProcessDeptAuthorityList入口】body={}", body);
        try {
            Object modelIdObj = body.get("modelId");
            String modelId = modelIdObj == null ? null : modelIdObj.toString();
            String authType = (String) body.get("authType");

            Integer authorityType = convertAuthType(authType);
            List<ProcessAuthorityDTO> list = processAuthorityService.findProcessDeptAuthorityList(modelId, authorityType);
            log.info("【权限查询-findProcessDeptAuthorityList】modelId={}, authorityType={}, 返回 {} 条",
                    modelId, authorityType, list == null ? 0 : list.size());

            return R.ok(list);
        } catch (Exception e) {
            log.error("查询部门权限列表失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    // ==================== 岗位权限（兼容） ====================

    /**
     * 保存岗位权限
     */
    @PostMapping("/saveProcessPostAuthority")
    @Operation(summary = "保存岗位权限(兼容)")
    public R<Void> saveProcessPostAuthority(@RequestBody Map<String, Object> body) {
        assertAuthorityManageAdmin();
        try {
            Object modelIdObj = body.get("modelId");
            String modelId = modelIdObj == null ? null : modelIdObj.toString();
            String authType = (String) body.get("authType");
            log.info("【权限保存-saveProcessPostAuthority】modelId={}({}), authType={}, dataList size={}",
                    modelId, modelId == null ? "null" : modelId.getClass().getSimpleName(),
                    authType,
                    body.get("dataList") instanceof java.util.List ? ((java.util.List<?>) body.get("dataList")).size() : 0);

            @SuppressWarnings("unchecked")
            List<Map<String, Object>> dataListRaw = (List<Map<String, Object>>) body.get("dataList");
            List<Map<String, String>> dataList = dataListRaw == null ? new java.util.ArrayList<>() : dataListRaw.stream()
                    .map(ProcessAuthorityController::coerceMapToString)
                    .collect(java.util.stream.Collectors.toList());

            Integer authorityType = convertAuthType(authType);
            processAuthorityService.saveProcessPostAuthority(modelId, authorityType, dataList);
            log.info("【权限保存-saveProcessPostAuthority】service 执行完成");

            return R.ok("success");
        } catch (Exception e) {
            log.error("保存岗位权限失败", e);
            return R.fail("保存失败: " + e.getMessage());
        }
    }

    /**
     * 删除岗位权限
     */
    @PostMapping("/deleteProcessPostAuthority")
    @Operation(summary = "删除岗位权限(兼容)")
    @SaCheckPermission("workflow:authority:remove")
    public R<Void> deleteProcessPostAuthority(@RequestBody Map<String, Object> body) {
        try {
            String modelId = stringValue(body.get("modelId"));
            String postId = stringValue(body.get("postId"));
            String authType = stringValue(body.get("authType"));

            Integer authorityType = convertAuthType(authType);
            processAuthorityService.deleteProcessPostAuthority(modelId, postId, authorityType);

            return R.ok("success");
        } catch (Exception e) {
            log.error("删除岗位权限失败", e);
            return R.fail("删除失败: " + e.getMessage());
        }
    }

    /**
     * 删除所有岗位权限
     */
    @PostMapping("/deleteAllProcessPostAuthority")
    @Operation(summary = "删除所有岗位权限(兼容)")
    @SaCheckPermission("workflow:authority:remove")
    public R<Void> deleteAllProcessPostAuthority(@RequestBody Map<String, Object> body) {
        try {
            String modelId = stringValue(body.get("modelId"));
            String authType = stringValue(body.get("authType"));

            Integer authorityType = convertAuthType(authType);
            processAuthorityService.deleteAllProcessPostAuthority(modelId, authorityType);

            return R.ok("success");
        } catch (Exception e) {
            log.error("删除所有岗位权限失败", e);
            return R.fail("删除失败: " + e.getMessage());
        }
    }

    /**
     * 查询岗位权限列表
     */
    @PostMapping("/findProcessPostAuthorityList")
    @Operation(summary = "查询岗位权限列表(兼容)")
    public R<List<ProcessAuthorityDTO>> findProcessPostAuthorityList(@RequestBody Map<String, Object> body) {
        log.info("【权限查询-findProcessPostAuthorityList入口】body={}", body);
        try {
            Object modelIdObj = body.get("modelId");
            String modelId = modelIdObj == null ? null : modelIdObj.toString();
            String authType = (String) body.get("authType");

            Integer authorityType = convertAuthType(authType);
            List<ProcessAuthorityDTO> list = processAuthorityService.findProcessPostAuthorityList(modelId, authorityType);
            log.info("【权限查询-findProcessPostAuthorityList】modelId={}, authorityType={}, 返回 {} 条",
                    modelId, authorityType, list == null ? 0 : list.size());

            return R.ok(list);
        } catch (Exception e) {
            log.error("查询岗位权限列表失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    // ==================== 角色权限（兼容） ====================

    /**
     * 保存角色权限
     */
    @PostMapping("/saveProcessRoleAuthority")
    @Operation(summary = "保存角色权限(兼容)")
    public R<Void> saveProcessRoleAuthority(@RequestBody Map<String, Object> body) {
        assertAuthorityManageAdmin();
        try {
            Object modelIdObj = body.get("modelId");
            String modelId = modelIdObj == null ? null : modelIdObj.toString();
            String authType = (String) body.get("authType");
            log.info("【权限保存-saveProcessRoleAuthority】modelId={}({}), authType={}, dataList size={}",
                    modelId, modelId == null ? "null" : modelId.getClass().getSimpleName(),
                    authType,
                    body.get("dataList") instanceof java.util.List ? ((java.util.List<?>) body.get("dataList")).size() : 0);

            @SuppressWarnings("unchecked")
            List<Map<String, Object>> dataListRaw = (List<Map<String, Object>>) body.get("dataList");
            List<Map<String, String>> dataList = dataListRaw == null ? new java.util.ArrayList<>() : dataListRaw.stream()
                    .map(ProcessAuthorityController::coerceMapToString)
                    .collect(java.util.stream.Collectors.toList());

            Integer authorityType = convertAuthType(authType);
            processAuthorityService.saveProcessRoleAuthority(modelId, authorityType, dataList);
            log.info("【权限保存-saveProcessRoleAuthority】service 执行完成");

            return R.ok("success");
        } catch (Exception e) {
            log.error("保存角色权限失败", e);
            return R.fail("保存失败: " + e.getMessage());
        }
    }

    /**
     * 删除角色权限
     */
    @PostMapping("/deleteProcessRoleAuthority")
    @Operation(summary = "删除角色权限(兼容)")
    @SaCheckPermission("workflow:authority:remove")
    public R<Void> deleteProcessRoleAuthority(@RequestBody Map<String, Object> body) {
        try {
            String modelId = stringValue(body.get("modelId"));
            String roleId = stringValue(body.get("roleId"));
            String authType = stringValue(body.get("authType"));

            Integer authorityType = convertAuthType(authType);
            processAuthorityService.deleteProcessRoleAuthority(modelId, roleId, authorityType);

            return R.ok("success");
        } catch (Exception e) {
            log.error("删除角色权限失败", e);
            return R.fail("删除失败: " + e.getMessage());
        }
    }

    /**
     * 删除所有角色权限
     */
    @PostMapping("/deleteAllProcessRoleAuthority")
    @Operation(summary = "删除所有角色权限(兼容)")
    @SaCheckPermission("workflow:authority:remove")
    public R<Void> deleteAllProcessRoleAuthority(@RequestBody Map<String, Object> body) {
        try {
            String modelId = stringValue(body.get("modelId"));
            String authType = stringValue(body.get("authType"));

            Integer authorityType = convertAuthType(authType);
            processAuthorityService.deleteAllProcessRoleAuthority(modelId, authorityType);

            return R.ok("success");
        } catch (Exception e) {
            log.error("删除所有角色权限失败", e);
            return R.fail("删除失败: " + e.getMessage());
        }
    }

    /**
     * 查询角色权限列表
     */
    @PostMapping("/findProcessRoleAuthorityList")
    @Operation(summary = "查询角色权限列表(兼容)")
    public R<List<ProcessAuthorityDTO>> findProcessRoleAuthorityList(@RequestBody Map<String, Object> body) {
        log.info("【权限查询-findProcessRoleAuthorityList入口】body={}", body);
        try {
            Object modelIdObj = body.get("modelId");
            String modelId = modelIdObj == null ? null : modelIdObj.toString();
            String authType = (String) body.get("authType");

            Integer authorityType = convertAuthType(authType);
            List<ProcessAuthorityDTO> list = processAuthorityService.findProcessRoleAuthorityList(modelId, authorityType);
            log.info("【权限查询-findProcessRoleAuthorityList】modelId={}, authorityType={}, 返回 {} 条",
                    modelId, authorityType, list == null ? 0 : list.size());

            return R.ok(list);
        } catch (Exception e) {
            log.error("查询角色权限列表失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 权限类型转换（对齐jiusysauthType字符串到新系统Integer类型）
     * jiusys：start/view/delete/super
     * 新系统：1-发起权限, 2-查看权限, 3-删除权限, 4-超级管理员
     */
    private Integer convertAuthType(String authType) {
        if (authType == null || authType.isBlank()) {
            return 1;
        }
        return switch (authType) {
            case "start" -> 1;
            case "view" -> 2;
            case "delete" -> 3;
            case "super" -> 4;
            default -> 1;
        };
    }

    /**
     * 安全地把请求体中的任意类型字段（String / Number / null）转换为 String。
     * 前端 axios 序列化时，id 是 number，强转 (String) 会抛 ClassCastException，
     * 必须用 Object.toString() 兜底。
     */
    /**
     * 安全地把请求体中的任意类型字段（String / Number / null）转换为 String。
     * 前端 axios 序列化时，id 是 number，强转 (String) 会抛 ClassCastException，
     * 必须用 Object.toString() 兜底。
     */
    private static String stringValue(Object value) {
        return value == null ? null : value.toString();
    }

    /**
     * 把 dataList 中每条 Map 的所有 value 强制转为 String。
     * 解决前端发 deptId/roleId/postId 时是 number（来自部门树/角色树），而后端期望 String 的类型不匹配问题。
     */
    private static java.util.Map<String, String> coerceMapToString(java.util.Map<String, Object> raw) {
        java.util.Map<String, String> out = new java.util.LinkedHashMap<>();
        if (raw == null) return out;
        raw.forEach((k, v) -> out.put(k, v == null ? null : v.toString()));
        return out;
    }

    /**
     * 039)：流程授权保存类写操作。模块内无已注册的
     * workflow:authority:edit 权限点（新增需数据库菜单配置，否则全员 403），
     * 按 fix-spec 权限点决策规则③内联管理员守卫；删除类复用已注册的 workflow:authority:remove。
     */
    private void assertAuthorityManageAdmin() {
        if (!SecurityUtils.isAdmin()) {
            throw new WorkflowBusinessException(403, "无权限配置流程授权，请联系管理员");
        }
    }
}
