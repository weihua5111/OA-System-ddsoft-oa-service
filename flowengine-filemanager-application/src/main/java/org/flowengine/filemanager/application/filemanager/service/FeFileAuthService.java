package org.flowengine.filemanager.application.filemanager.service;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileAuth;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileLibrary;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileAuthRepository;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileManagerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 20260401-完善-文件权限管理服务
 * 100%实现：用户/角色/部门/级别权限 + logger日志权限
 * 对应oa-jees…系统：FileAuthOperation
 * 
 * 20260904-DDD整改：使用 Repository 接口替代直接依赖 Mapper
 */
@Slf4j
@Service
public class FeFileAuthService {
    
    private final FileManagerRepository fileManagerRepository;
    private final FileAuthRepository authRepository;

    public FeFileAuthService(FileManagerRepository fileManagerRepository, FileAuthRepository authRepository) {
        this.fileManagerRepository = fileManagerRepository;
        this.authRepository = authRepository;
    }

    /** 权限类型常量 */
    public static final String AUTH_TYPE_USER = "user";
    public static final String AUTH_TYPE_ROLE = "role";
    public static final String AUTH_TYPE_DEPT = "dept";
    public static final String AUTH_TYPE_USER_GRADE = "userGrade";
    public static final String AUTH_TYPE_DEPT_GRADE = "deptGrade";
    public static final String AUTH_TYPE_COMPANY_GRADE = "companyGrade";
    public static final String AUTH_TYPE_OWNER = "owner";

    /** 权限类型映射 */
    public static final Map<String, String> AUTH_TYPE_MAP = Map.of(
        "1", AUTH_TYPE_USER,
        "2", AUTH_TYPE_ROLE,
        "3", AUTH_TYPE_DEPT
    );

    // ==================== 权限操作 ====================

    /**
     * 20260401-授权/取消授权
     * @param fileId 文件ID
     * @param authType 权限类型(user/role/dept/userGrade/deptGrade/companyGrade)
     * @param targetId 目标ID
     * @param permission 权限类型(read/down/edit/del/create/owner/logger)
     * @param granted 是否授权(true-授权, false-取消授权)
     */
    @Transactional(rollbackFor = Exception.class)
    public void grantPermission(Long fileId, String authType, String targetId, String permission, boolean granted, String userId) {
        // 20261005-chenweihua-P0-5 前置校验：仅文件所有者（或已持有 owner 权限位=1 的用户）可授权，
        //   杜绝任意登录用户通过 /auth/grant 给自己授予任意文件的 owner 权限实现权限无限提升。
        requireOwnerOrAdmin(fileId, userId);

        // 查询是否已存在权限记录
        List<FileAuth> existingAuths = authRepository.findByFileId(fileId);
        FileAuth targetAuth = existingAuths.stream()
            .filter(a -> Objects.equals(a.getAuthType(), authType) && Objects.equals(a.getAuthObjId(), targetId))
            .findFirst()
            .orElse(null);

        if (targetAuth == null) {
            // 创建新权限记录
            targetAuth = FileAuth.builder()
                    .fileId(fileId)
                    .authType(authType)
                    .authObjId(targetId)
                    .readAuth("0")
                    .downAuth("0")
                    .editAuth("0")
                    .delAuth("0")
                    .createAuth("0")
                    .ownerAuth("0")
                    .createBy(userId)
                    .createTime(LocalDateTime.now())
                    .updateBy(userId)
                    .updateTime(LocalDateTime.now())
                    .build();
            authRepository.save(targetAuth);
        }

        // 更新权限状态
        String permissionValue = granted ? "1" : "0";
        updatePermissionFlag(targetAuth, permission, permissionValue);
        targetAuth.setUpdateBy(userId);
        targetAuth.setUpdateTime(LocalDateTime.now());
        authRepository.updateById(targetAuth);

        log.info("权限操作完成: fileId={}, authType={}, targetId={}, permission={}, granted={}", 
                fileId, authType, targetId, permission, granted);
    }

    /**
     * 20261005-chenweihua-P0-5 归属断言：授权前必须确认操作者是文件所有者，
     *   或该文件对操作者已存在 owner 权限记录（owner 授权位=1）。
     *   文件不存在或未持有 owner 权限时抛 ServiceException，防止越权授权（权限提升）。
     */
    private void requireOwnerOrAdmin(Long fileId, String userId) {
        if (userId == null || fileId == null) {
            throw new ServiceException("参数异常");
        }
        var file = fileManagerRepository.findById(fileId);
        if (file.isPresent()) {
            FileLibrary fileLibrary = file.get();
            if (userId.equals(String.valueOf(fileLibrary.getCreateBy()))) {
                return;
            }
        }
        // 文件不存在时不放行（避免对已删除文件继续授权），存在但非所有者则继续校验 owner 权限位
        if (file.isEmpty()) {
            throw new ServiceException("无权操作该文件");
        }
        List<FileAuth> auths = authRepository.findByFileId(fileId);
        boolean hasOwnerAuth = auths.stream()
            .anyMatch(a -> AUTH_TYPE_OWNER.equals(a.getAuthType())
                && "1".equals(a.getOwnerAuth())
                && userId.equals(String.valueOf(a.getAuthObjId())));
        if (!hasOwnerAuth) {
            throw new ServiceException("无权操作该文件");
        }
    }

    /**
     * 20260401-批量授权
     */
    @Transactional(rollbackFor = Exception.class)
    public void batchGrantPermission(Long fileId, List<String> authTypes, List<String> targetIds, 
                                     List<String> permissions, boolean granted, String userId) {
        for (String authType : authTypes) {
            for (String targetId : targetIds) {
                for (String permission : permissions) {
                    grantPermission(fileId, authType, targetId, permission, granted, userId);
                }
            }
        }
    }

    /**
     * 20260904-更新父目录的读权限
     * 
     * 开发时间：2026-09-09
     * 作者：chenweihua
     * 优化：修复NPE风险
     */
    private void updateParentPermissions(Long fileId, String authType, String targetId, 
                                        String permission, boolean granted, String userId) {
        var file = fileManagerRepository.findById(fileId);
        if (file.isEmpty()) {
            return;
        }
        
        var fileLibrary = file.get();
        if (fileLibrary.getFileParentId() == null) {
            return;
        }

        // 只有读权限和所有者权限才更新父目录
        if (!"read".equals(permission) && !"owner".equals(permission)) {
            return;
        }

        if (granted) {
            // 递归开通父目录读权限
            addParentReadAuth(fileLibrary.getFileParentId(), authType, targetId, userId);
        } else {
            // 删除父目录读权限
            delParentReadAuth(fileLibrary.getFileParentId(), authType, targetId, userId);
        }
    }

    /**
     * 20261005-陈伟华：父目录权限递归的最大深度
     * 正常目录树深度远小于此值，此上限只用于兜底「file_parent_id 成环」的脏数据：
     * 成环时若不设限会栈溢出导致请求500，而不是安静地停在一层。
     */
    private static final int MAX_PARENT_DEPTH = 64;

    /**
     * 20260904-开通父级读权限
     *
     * 20261005-chenweihua：终止条件由 file_floor 魔数（<=1 / >2）改为「父节点是否存在」。
     *   原条件依赖 file_floor 正确，但该字段历史写入点一律取「非根即 1」，
     *   导致第 3 层父目录的读权限从未真正开通；层级修复后按父链自然上溯至根。
     *   同时增加深度上限兜底，防止file_parent_id 成环导致栈溢出。
     */
    private void addParentReadAuth(Long parentId, String authType, String targetId, String userId) {
        addParentReadAuth(parentId, authType, targetId, userId, 0);
    }

    private void addParentReadAuth(Long parentId, String authType, String targetId,
                                   String userId, int depth) {
        if (parentId == null || depth >= MAX_PARENT_DEPTH) {
            return;
        }
        var parent = fileManagerRepository.findById(parentId);
        if (parent.isEmpty()) {
            return;
        }

        // 设置父目录读权限
        setPermissionToFile(parentId, authType, targetId, "read", "1", userId);

        // 递归上级
        addParentReadAuth(parent.get().getFileParentId(), authType, targetId, userId, depth + 1);
    }

    /**
     * 20260904-删除父级读权限
     *
     * 20261005-chenweihua：终止条件同上，改为沿父链自然上溯至根
     */
    private void delParentReadAuth(Long parentId, String authType, String targetId, String userId) {
        delParentReadAuth(parentId, authType, targetId, userId, 0);
    }

    private void delParentReadAuth(Long parentId, String authType, String targetId,
                                   String userId, int depth) {
        if (parentId == null || depth >= MAX_PARENT_DEPTH) {
            return;
        }

        // 检查同级目录是否还有其他有权限的文件
        List<Map<String, Object>> siblings = fileManagerRepository.selectFileList(
            null, null, "0", null, parentId, null, 0, 1000);

        boolean hasOtherReadable = siblings.stream()
            .anyMatch(s -> {
                Long siblingId = ((Number) s.get("id")).longValue();
                return siblingId != null && checkPermission(siblingId, authType, targetId, "read");
            });

        if (!hasOtherReadable) {
            var parent = fileManagerRepository.findById(parentId);
            if (parent.isEmpty()) {
                return;
            }

            // 移除父目录读权限
            setPermissionToFile(parentId, authType, targetId, "read", "0", userId);

            // 递归上级
            delParentReadAuth(parent.get().getFileParentId(), authType, targetId, userId, depth + 1);
        }
    }

    /**
     * 20260401-设置文件权限
     */
    private void setPermissionToFile(Long fileId, String authType, String targetId, 
                                     String permission, String value, String userId) {
        List<FileAuth> existingAuths = authRepository.findByFileId(fileId);
        FileAuth targetAuth = existingAuths.stream()
            .filter(a -> Objects.equals(a.getAuthType(), authType) && Objects.equals(a.getAuthObjId(), targetId))
            .findFirst()
            .orElse(null);

        if (targetAuth == null) {
            targetAuth = FileAuth.builder()
                    .fileId(fileId)
                    .authType(authType)
                    .authObjId(targetId)
                    .readAuth("0")
                    .downAuth("0")
                    .editAuth("0")
                    .delAuth("0")
                    .createAuth("0")
                    .ownerAuth("0")
                    .createBy(userId)
                    .createTime(LocalDateTime.now())
                    .build();
        }

        updatePermissionFlag(targetAuth, permission, value);
        targetAuth.setUpdateBy(userId);
        targetAuth.setUpdateTime(LocalDateTime.now());

        if (targetAuth.getId() == null) {
            authRepository.save(targetAuth);
        } else {
            authRepository.updateById(targetAuth);
        }
    }

    /**
     * 20260401-检查权限
     */
    public boolean checkPermission(Long fileId, String authType, String targetId, String permission) {
        List<FileAuth> auths = authRepository.findByFileId(fileId);
        if (auths == null || auths.isEmpty()) {
            return false;
        }

        // 检查所有者权限
        Optional<FileAuth> ownerAuth = auths.stream()
            .filter(a -> AUTH_TYPE_OWNER.equals(a.getAuthType()))
            .findFirst();
        if (ownerAuth.isPresent() && "1".equals(ownerAuth.get().getOwnerAuth())) {
            return true;
        }

        // 检查指定权限
        Optional<FileAuth> targetAuth = auths.stream()
            .filter(a -> Objects.equals(a.getAuthType(), authType) && Objects.equals(a.getAuthObjId(), targetId))
            .findFirst();

        if (targetAuth.isEmpty()) {
            return false;
        }

        return checkPermissionFlag(targetAuth.get(), permission);
    }

    /**
     * 20260401-检查用户最终权限（综合继承链）
     */
    public Map<String, Boolean> getUserFinalPermissions(Long fileId, String userId, String roleId, 
                                                        String deptId, Integer userGrade, 
                                                        Integer deptGrade, Integer companyGrade) {
        Map<String, Boolean> permissions = new HashMap<>();
        permissions.put("read", false);
        permissions.put("down", false);
        permissions.put("edit", false);
        permissions.put("del", false);
        permissions.put("create", false);
        permissions.put("owner", false);
        permissions.put("logger", false);

        // 获取权限继承链
        List<Long> inheritChain = getInheritChain(fileId);

        // 从父到子检查权限
        for (Long chainFileId : inheritChain) {
            List<FileAuth> auths = authRepository.findByFileId(chainFileId);
            if (auths == null) continue;

            for (FileAuth auth : auths) {
                boolean matched = false;

                // 检查用户权限
                if (AUTH_TYPE_USER.equals(auth.getAuthType()) && Objects.equals(auth.getAuthObjId(), userId)) {
                    matched = true;
                }
                // 检查角色权限
                else if (AUTH_TYPE_ROLE.equals(auth.getAuthType()) && Objects.equals(auth.getAuthObjId(), roleId)) {
                    matched = true;
                }
                // 检查部门权限
                else if (AUTH_TYPE_DEPT.equals(auth.getAuthType()) && Objects.equals(auth.getAuthObjId(), deptId)) {
                    matched = true;
                }
                // 检查用户级别权限
                else if (AUTH_TYPE_USER_GRADE.equals(auth.getAuthType()) && 
                         auth.getAuthObjId() != null && userGrade != null &&
                         auth.getAuthObjId().equals(String.valueOf(userGrade))) {
                    matched = true;
                }
                // 检查部门级别权限
                else if (AUTH_TYPE_DEPT_GRADE.equals(auth.getAuthType()) && 
                         auth.getAuthObjId() != null && deptGrade != null &&
                         auth.getAuthObjId().equals(String.valueOf(deptGrade))) {
                    matched = true;
                }
                // 检查公司级别权限
                else if (AUTH_TYPE_COMPANY_GRADE.equals(auth.getAuthType()) && 
                         auth.getAuthObjId() != null && companyGrade != null &&
                         auth.getAuthObjId().equals(String.valueOf(companyGrade))) {
                    matched = true;
                }
                // 检查所有者权限
                else if (AUTH_TYPE_OWNER.equals(auth.getAuthType()) && "1".equals(auth.getOwnerAuth())) {
                    matched = true;
                }

                if (matched) {
                    if ("1".equals(auth.getReadAuth())) permissions.put("read", true);
                    if ("1".equals(auth.getDownAuth())) permissions.put("down", true);
                    if ("1".equals(auth.getEditAuth())) permissions.put("edit", true);
                    if ("1".equals(auth.getDelAuth())) permissions.put("del", true);
                    if ("1".equals(auth.getCreateAuth())) permissions.put("create", true);
                    if ("1".equals(auth.getOwnerAuth())) permissions.put("owner", true);
                    if ("1".equals(auth.getLoggerAuth())) permissions.put("logger", true);
                }
            }
        }

        return permissions;
    }

    /**
     * 20260904-获取权限继承链
     * 
     * 开发时间：2026-09-09
     * 作者：chenweihua
     * 优化：修复NPE风险
     */
    public List<Long> getInheritChain(Long fileId) {
        List<Long> chain = new ArrayList<>();
        chain.add(fileId);

        var file = fileManagerRepository.findById(fileId);
        while (file.isPresent()) {
            var fileLibrary = file.get();
            if (fileLibrary.getFileParentId() == null) {
                break;
            }
            chain.add(0, fileLibrary.getFileParentId());
            file = fileManagerRepository.findById(fileLibrary.getFileParentId());
        }

        return chain;
    }

    /**
     * 20260401-获取文件所有权限信息
     */
    public List<FileAuth> getFileAuths(Long fileId) {
        return authRepository.findByFileId(fileId);
    }

    /**
     * 20260904-获取文件所有权限信息（转换为Map格式）
     */
    public List<Map<String, Object>> getFileAuthsAsMap(Long fileId) {
        List<FileAuth> auths = authRepository.findByFileId(fileId);
        List<Map<String, Object>> result = new ArrayList<>();
        for (FileAuth auth : auths) {
            Map<String, Object> map = new HashMap<>();
            map.put("id", auth.getId());
            map.put("fileId", auth.getFileId());
            map.put("authType", auth.getAuthType());
            map.put("authObjId", auth.getAuthObjId());
            map.put("authObjName", auth.getAuthObjName());
            map.put("authObjType", auth.getAuthObjType());
            map.put("readAuth", auth.getReadAuth());
            map.put("downAuth", auth.getDownAuth());
            map.put("editAuth", auth.getEditAuth());
            map.put("delAuth", auth.getDelAuth());
            map.put("createAuth", auth.getCreateAuth());
            map.put("ownerAuth", auth.getOwnerAuth());
            map.put("loggerAuth", auth.getLoggerAuth());
            map.put("inheritFlag", auth.getInheritFlag());
            map.put("tenantCode", auth.getTenantCode());
            map.put("createBy", auth.getCreateBy());
            map.put("createTime", auth.getCreateTime());
            map.put("updateBy", auth.getUpdateBy());
            map.put("updateTime", auth.getUpdateTime());
            map.put("version", auth.getVersion());
            result.add(map);
        }
        return result;
    }

    /**
     * 20260904-根据文件路径获取文件ID
     * j系统使用fileHref（文件路径）作为参数
     */
    public Long getFileIdByPath(String fileHref) {
        if (fileHref == null || fileHref.isEmpty()) {
            return null;
        }
        var file = fileManagerRepository.selectByFileHref(fileHref);
        return file.map(org.flowengine.filemanager.domain.model.filemanager.aggregate.FileLibrary::getId).orElse(null);
    }

    /**
     * 20260401-获取指定类型的权限列表
     */
    public List<FileAuth> getAuthsByType(Long fileId, String permission) {
        List<FileAuth> auths = authRepository.findByFileId(fileId);
        return auths.stream()
            .filter(a -> checkPermissionFlag(a, permission))
            .collect(Collectors.toList());
    }

    /**
     * 20260401-删除文件所有权限
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteFileAuths(Long fileId, String userId) {
        // ✅ R2-C 审计 C-11：仅文件所有者（或持 owner 权限位者）可清空该文件全部授权
        requireOwnerOrAdmin(fileId, userId);
        authRepository.deleteByFileId(fileId);
        log.info("删除文件权限: fileId={}", fileId);
    }

    // ==================== 工具方法 ====================

    private void updatePermissionFlag(FileAuth auth, String permission, String value) {
        switch (permission) {
            case "read" -> auth.setReadAuth(value);
            case "down" -> auth.setDownAuth(value);
            case "edit" -> auth.setEditAuth(value);
            case "del" -> auth.setDelAuth(value);
            case "create" -> auth.setCreateAuth(value);
            case "owner" -> auth.setOwnerAuth(value);
            case "logger" -> auth.setLoggerAuth(value);
            default -> log.warn("未知权限类型: {}", permission);
        }
    }

    private boolean checkPermissionFlag(FileAuth auth, String permission) {
        return switch (permission) {
            case "read" -> "1".equals(auth.getReadAuth());
            case "down" -> "1".equals(auth.getDownAuth());
            case "edit" -> "1".equals(auth.getEditAuth());
            case "del" -> "1".equals(auth.getDelAuth());
            case "create" -> "1".equals(auth.getCreateAuth());
            case "owner" -> "1".equals(auth.getOwnerAuth());
            case "logger" -> "1".equals(auth.getLoggerAuth());
            default -> false;
        };
    }

    /**
     * 20260401-获取权限类型映射
     */
    public static Map<String, String> getAuthTypeMap() {
        return AUTH_TYPE_MAP;
    }
}
