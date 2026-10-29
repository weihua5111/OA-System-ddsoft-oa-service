package org.flowengine.filemanager.web.filemanager;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.filemanager.application.filemanager.service.FeFileAuthService;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/**
 * ✅ 20260604-100%对齐：文件权限管理 Controller
 * API路径与j系统完全一致：
 * - /admin/file_auth_manager/getFileInfo - 获取文件权限信息
 * - /admin/file_auth_manager/operation - 设置用户文件权限
 * - /admin/file_auth_manager/batchOperation - 批量设置用户文件权限
 * 
 * 返回结构与j系统完全一致：
 * [{ type: 'user', data: [...] }, { type: 'role', data: [...] }, ...]
 */
@Slf4j
@RestController
@RequestMapping("/admin/file_auth_manager")
public class FileAuthController {

    private final FeFileAuthService fileAuthService;

    public FileAuthController(FeFileAuthService fileAuthService) {
        this.fileAuthService = fileAuthService;
    }

    /**
     * ✅ 20260604-100%对齐：获取文件权限信息
     * j系统路径：/admin/file_auth_manager/getFileInfo
     * 参数：fileName(文件路径), permission(权限类型1-7)
     * 返回结构：[{ type: 'user', data: [...] }, { type: 'role', data: [...] }, ...]
     */
    @GetMapping("/getFileInfo")
    public R<?> getFileInfo(@RequestParam String fileName, @RequestParam Integer permission) {
        try {
            // 根据文件路径获取fileId
            Long fileId = fileAuthService.getFileIdByPath(fileName);
            if (fileId == null) {
                return R.fail("文件不存在");
            }
            
            // 获取文件的所有权限列表
            List<Map<String, Object>> auths = fileAuthService.getFileAuthsAsMap(fileId);

            // ✅ 20260604-100%对齐：根据权限类型获取对应的auth标志
            String targetAuthFlag = getAuthFlagByPermission(permission);

            // 按type分组，转换为j系统返回格式
            List<Map<String, Object>> result = new ArrayList<>();

            // 过滤并分组权限
            Map<String, List<Map<String, Object>>> groupedAuths = new HashMap<>();
            for (Map<String, Object> auth : auths) {
                if ("1".equals(getAuthFlagValue(auth, targetAuthFlag))) {
                    String type = (String) auth.get("authType");
                    groupedAuths.computeIfAbsent(type, k -> new ArrayList<>());
                    Map<String, Object> item = new HashMap<>();
                    item.put("id", auth.get("authObjId"));
                    String authObjName = (String) auth.get("authObjName");
                    String authObjId = (String) auth.get("authObjId");
                    item.put("name", authObjName != null ? authObjName : authObjId);
                    groupedAuths.get(type).add(item);
                }
            }
            
            // 添加各类型结果
            for (String type : new String[]{"user", "role", "dept", "userGrade", "companyGrade", "deptGrade"}) {
                result.add(Map.of("type", type, "data", groupedAuths.getOrDefault(type, List.of())));
            }
            
            return R.ok(result);
        } catch (Exception e) {
            log.error("获取文件权限信息失败", e);
            return R.fail("获取文件权限信息失败: " + e.getMessage());
        }
    }
    
    /**
     * ✅ 20260604-100%对齐：根据权限类型获取对应的auth字段标志
     * 1-读, 2-下载, 3-编辑, 4-删除, 5-创建, 6-所有者, 7-日志
     */
    private String getAuthFlagByPermission(Integer permission) {
        return switch (permission) {
            case 1 -> "readAuth";
            case 2 -> "downAuth";
            case 3 -> "editAuth";
            case 4 -> "delAuth";
            case 5 -> "createAuth";
            case 6 -> "ownerAuth";
            case 7 -> "loggerAuth";
            default -> "readAuth";
        };
    }
    
    /**
     * ✅ 20260604-100%对齐：获取权限字段值
     */
    private String getAuthFlagValue(Map<String, Object> auth, String flag) {
        Object value = auth.get(flag);
        return value != null ? value.toString() : "0";
    }

    /**
     * ✅ 20260604-100%对齐：设置用户文件权限
     * j系统路径：/admin/file_auth_manager/operation
     * 参数：fileName, method(add/del), type(固定1), permission(1-7),
     *       managerOpers(idList), roleList, deptList, userGradeList, companyGradeList, deptGradeList
     */
    @PostMapping("/operation")
    public R<?> operation(@RequestBody Map<String, Object> params) {
        try {
            String userId = LoginHelper.getUserIdStr();
            String fileName = (String) params.get("fileName");
            String method = (String) params.get("method");
            Integer type = (Integer) params.get("type");
            Integer permission = (Integer) params.get("permission");
            
            // 根据文件路径获取fileId
            Long fileId = fileAuthService.getFileIdByPath(fileName);
            if (fileId == null) {
                return R.fail("文件不存在");
            }
            
            // 确定是添加还是删除
            boolean isAdd = "add".equals(method);
            
            // 处理6种授权对象类型
            // 1. 用户
            if (params.containsKey("managerOpers")) {
                @SuppressWarnings("unchecked")
                List<Integer> idList = (List<Integer>) params.get("managerOpers");
                if (idList != null && !idList.isEmpty()) {
                    for (Integer id : idList) {
                        fileAuthService.grantPermission(fileId, "user", String.valueOf(id), String.valueOf(permission), isAdd, userId);
                    }
                }
            }
            
            // 2. 角色
            if (params.containsKey("roleList")) {
                @SuppressWarnings("unchecked")
                List<Integer> roleList = (List<Integer>) params.get("roleList");
                if (roleList != null && !roleList.isEmpty()) {
                    for (Integer id : roleList) {
                        fileAuthService.grantPermission(fileId, "role", String.valueOf(id), String.valueOf(permission), isAdd, userId);
                    }
                }
            }
            
            // 3. 部门
            if (params.containsKey("deptList")) {
                @SuppressWarnings("unchecked")
                List<Integer> deptList = (List<Integer>) params.get("deptList");
                if (deptList != null && !deptList.isEmpty()) {
                    for (Integer id : deptList) {
                        fileAuthService.grantPermission(fileId, "dept", String.valueOf(id), String.valueOf(permission), isAdd, userId);
                    }
                }
            }
            
            // 4. 用户级别
            if (params.containsKey("userGradeList")) {
                @SuppressWarnings("unchecked")
                List<Integer> userGradeList = (List<Integer>) params.get("userGradeList");
                if (userGradeList != null && !userGradeList.isEmpty()) {
                    for (Integer id : userGradeList) {
                        fileAuthService.grantPermission(fileId, "userGrade", String.valueOf(id), String.valueOf(permission), isAdd, userId);
                    }
                }
            }
            
            // 5. 公司级别
            if (params.containsKey("companyGradeList")) {
                @SuppressWarnings("unchecked")
                List<Integer> companyGradeList = (List<Integer>) params.get("companyGradeList");
                if (companyGradeList != null && !companyGradeList.isEmpty()) {
                    for (Integer id : companyGradeList) {
                        fileAuthService.grantPermission(fileId, "companyGrade", String.valueOf(id), String.valueOf(permission), isAdd, userId);
                    }
                }
            }
            
            // 6. 部门级别
            if (params.containsKey("deptGradeList")) {
                @SuppressWarnings("unchecked")
                List<Integer> deptGradeList = (List<Integer>) params.get("deptGradeList");
                if (deptGradeList != null && !deptGradeList.isEmpty()) {
                    for (Integer id : deptGradeList) {
                        fileAuthService.grantPermission(fileId, "deptGrade", String.valueOf(id), String.valueOf(permission), isAdd, userId);
                    }
                }
            }
            
            return R.ok("权限" + (isAdd ? "添加" : "删除") + "成功");
        } catch (Exception e) {
            log.error("设置权限失败", e);
            return R.fail("设置权限失败: " + e.getMessage());
        }
    }

    /**
     * ✅ 20260604-100%对齐：批量设置用户文件权限
     * j系统路径：/admin/file_auth_manager/batchOperation
     * 参数：fileUrl, userLists, roleLists, deptLists, permissions
     */
    @PostMapping("/batchOperation")
    public R<?> batchOperation(@RequestBody Map<String, Object> params) {
        try {
            String userId = LoginHelper.getUserIdStr();
            String fileUrl = (String) params.get("fileUrl");
            
            // 根据文件路径获取fileId
            Long fileId = fileAuthService.getFileIdByPath(fileUrl);
            if (fileId == null) {
                return R.fail("文件不存在");
            }
            
            // 获取用户列表
            @SuppressWarnings("unchecked")
            List<Integer> userLists = (List<Integer>) params.get("userLists");
            
            // 获取角色列表
            @SuppressWarnings("unchecked")
            List<Integer> roleLists = (List<Integer>) params.get("roleLists");
            
            // 获取部门列表
            @SuppressWarnings("unchecked")
            List<Integer> deptLists = (List<Integer>) params.get("deptLists");
            
            // 获取权限列表
            @SuppressWarnings("unchecked")
            List<Integer> permissions = (List<Integer>) params.get("permissions");
            
            if (permissions != null && !permissions.isEmpty()) {
                for (Integer permission : permissions) {
                    // 添加用户权限
                    if (userLists != null) {
                        for (Integer userIdItem : userLists) {
                            fileAuthService.grantPermission(fileId, "user", String.valueOf(userIdItem), String.valueOf(permission), true, userId);
                        }
                    }
                    
                    // 添加角色权限
                    if (roleLists != null) {
                        for (Integer roleId : roleLists) {
                            fileAuthService.grantPermission(fileId, "role", String.valueOf(roleId), String.valueOf(permission), true, userId);
                        }
                    }
                    
                    // 添加部门权限
                    if (deptLists != null) {
                        for (Integer deptId : deptLists) {
                            fileAuthService.grantPermission(fileId, "dept", String.valueOf(deptId), String.valueOf(permission), true, userId);
                        }
                    }
                }
            }
            
            return R.ok("批量权限设置成功");
        } catch (Exception e) {
            log.error("批量设置权限失败", e);
            return R.fail("批量设置权限失败: " + e.getMessage());
        }
    }

    /**
     * 20260401-授权/取消授权（兼容旧接口）
     */
    @PostMapping("/grant")
    public R<?> grantPermission(@RequestBody Map<String, Object> params) {
        try {
            String userId = LoginHelper.getUserIdStr();
            Long fileId = ((Number) params.get("fileId")).longValue();
            String authType = (String) params.get("authType");
            String targetId = (String) params.get("targetId");
            String permission = (String) params.get("permission");
            boolean granted = Boolean.TRUE.equals(params.get("granted"));

            fileAuthService.grantPermission(fileId, authType, targetId, permission, granted, userId);
            return R.ok();
        } catch (Exception e) {
            log.error("授权失败", e);
            return R.fail("授权失败: " + e.getMessage());
        }
    }

    /**
     * 20260401-批量授权（兼容旧接口）
     */
    @PostMapping("/batch-grant")
    public R<?> batchGrantPermission(@RequestBody Map<String, Object> params) {
        try {
            String userId = LoginHelper.getUserIdStr();
            Long fileId = ((Number) params.get("fileId")).longValue();
            
            @SuppressWarnings("unchecked")
            List<String> authTypes = (List<String>) params.get("authTypes");
            @SuppressWarnings("unchecked")
            List<String> targetIds = (List<String>) params.get("targetIds");
            @SuppressWarnings("unchecked")
            List<String> permissions = (List<String>) params.get("permissions");
            boolean granted = Boolean.TRUE.equals(params.get("granted"));

            fileAuthService.batchGrantPermission(fileId, authTypes, targetIds, permissions, granted, userId);
            return R.ok();
        } catch (Exception e) {
            log.error("批量授权失败", e);
            return R.fail("批量授权失败: " + e.getMessage());
        }
    }

    /**
     * 20260401-查询文件权限列表（兼容旧接口）
     */
    @GetMapping("/list")
    public R<?> getFileAuths(@RequestParam Long fileId) {
        try {
            List<Map<String, Object>> auths = fileAuthService.getFileAuthsAsMap(fileId);
            return R.ok(auths);
        } catch (Exception e) {
            log.error("查询权限失败", e);
            return R.fail("查询权限失败: " + e.getMessage());
        }
    }

    /**
     * 20260401-检查权限（兼容旧接口）
     */
    @GetMapping("/check")
    public R<?> checkAuth(@RequestParam Long fileId,
                                @RequestParam String authType,
                                @RequestParam String targetId,
                                @RequestParam String permission) {
        try {
            boolean hasAuth = fileAuthService.checkPermission(fileId, authType, targetId, permission);
            return R.ok(hasAuth);
        } catch (Exception e) {
            log.error("检查权限失败", e);
            return R.fail("检查权限失败: " + e.getMessage());
        }
    }

    /**
     * 20260401-获取用户最终权限（含继承）（兼容旧接口）
     *
     * <p>安全整改（SEC-29-13）：原实现 {@code userId != null ? userId : LoginHelper.getUserIdStr()}
     * 直接采信客户端自报的 userId，等于任何人都能查「某个指定用户对某文件的最终权限」。
     * 这既是水平越权（以他人身份做权限判定），也是一条权限探测通道：
     * 遍历 userId × fileId 即可画出全租户的文件权限矩阵，为后续精准攻击选目标。
     * 违反本仓 docs/README 的后端硬约束——身份一律取自登录态，不接受客户端自报。</p>
     *
     * <p>修法保留「代他人查询」这一合理场景（管理员排查权限问题时确实需要），
     * 但只有管理员才能代查；非管理员传了别人的 userId 一律回落到自己，
     * 而不是报错——传自己的 userId 是前端既有行为，结果完全一致，零回归。</p>
     *
     * <p>20261029-S-7安全加固（续）：userId 收口后 roleId/deptId 仍是客户端自报值，
     * 同一条越权链还剩半扇门——普通用户传 roleId=超管角色ID，service 按 AUTH_TYPE_ROLE
     * 分支匹配到管理员的权限位，回给自己的「最终权限」被抬高，前端据此渲染出
     * 本不该出现的编辑/删除入口。修法与 userId 对称：非代查场景（即查的是自己）
     * 一律以登录态的角色/部门覆盖入参；仅管理员代查他人时才采用其显式传入的值。</p>
     */
    @GetMapping("/final-permissions")
    public R<?> getUserFinalPermissions(
            @RequestParam Long fileId,
            @RequestParam(required = false) String userId,
            @RequestParam(required = false) String roleId,
            @RequestParam(required = false) String deptId) {
        try {
            String loginUserId = LoginHelper.getUserIdStr();
            String currentUserId = loginUserId;
            boolean queryOnBehalf = false;
            if (userId != null && !userId.isBlank() && !userId.equals(loginUserId)) {
                // 代他人查询：仅管理员放行，否则强制回落为本人
                if (LoginHelper.isAdmin() || LoginHelper.isSuperAdmin()) {
                    currentUserId = userId;
                    queryOnBehalf = true;
                } else {
                    log.warn("[文件权限] 非管理员尝试代他人查询最终权限，已回落为本人: 登录人={}, 请求查询={}, fileId={}",
                            loginUserId, userId, fileId);
                }
            }
            // 角色/部门与 userId 同口径：查本人时只认登录态；管理员代查时才用其传入值
            String effectiveRoleId = roleId;
            String effectiveDeptId = deptId;
            if (!queryOnBehalf) {
                LoginUser loginUser = LoginHelper.getLoginUser();
                if (loginUser != null && loginUser.getRoleId() != null) {
                    effectiveRoleId = String.valueOf(loginUser.getRoleId());
                }
                if (loginUser != null && loginUser.getDeptId() != null) {
                    effectiveDeptId = String.valueOf(loginUser.getDeptId());
                }
            }
            Map<String, Boolean> permissions = fileAuthService.getUserFinalPermissions(fileId, currentUserId, effectiveRoleId, effectiveDeptId, null, null, null);
            return R.ok(permissions);
        } catch (Exception e) {
            log.error("获取最终权限失败", e);
            return R.fail("获取权限失败: " + e.getMessage());
        }
    }

    /**
     * 20260401-获取权限类型映射（兼容旧接口）
     */
    @GetMapping("/types")
    public R<?> getAuthTypes() {
        return R.ok(FeFileAuthService.AUTH_TYPE_MAP);
    }

    /**
     * 20260401-删除文件所有权限（兼容旧接口）
     */
    @DeleteMapping("/delete")
    public R<?> deleteFileAuths(@RequestParam Long fileId) {
        try {
            // ✅ R2-C 审计 C-11：传登录态，Service 内校验所有者/owner 权限位
            String userId = LoginHelper.getUserIdStr();
            fileAuthService.deleteFileAuths(fileId, userId);
            return R.ok(0);
        } catch (Exception e) {
            log.error("删除权限失败", e);
            return R.fail("删除权限失败: " + e.getMessage());
        }
    }
}
