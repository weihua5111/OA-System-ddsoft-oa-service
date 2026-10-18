package org.flowengine.filemanager.application.filemanager.service;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileAuth;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileAuthRepository;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileManagerRepository;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 20260401-完善-文件权限继承服务
 * 100%实现：子文件自动继承父文件夹权限、继承链管理
 * 对应oa-jees…系统：FileAuthOperation (继承部分)
 * 
 * 20260904-DDD整改：使用 Repository 接口替代直接依赖 Mapper
 */
@Slf4j
@Service
public class FeFileInheritService {
    
    private final FileManagerRepository fileManagerRepository;
    private final FileAuthRepository authRepository;
    private final RedisTemplate<String, Object> redisTemplate;

    public FeFileInheritService(FileManagerRepository fileManagerRepository,
                               FileAuthRepository authRepository,
                               @Qualifier("fileManagerRedisTemplate") RedisTemplate<String, Object> redisTemplate) {
        this.fileManagerRepository = fileManagerRepository;
        this.authRepository = authRepository;
        this.redisTemplate = redisTemplate;
    }

    private static final String INHERIT_CACHE_KEY = "file:inherit:";
    private static final int INHERIT_CACHE_HOURS = 24;

    /**
     * 20260904-为文件/文件夹设置继承权限
     * 将父文件夹的权限自动继承给子文件
     */
    @Transactional(rollbackFor = Exception.class)
    public int inheritPermissions(Long parentId, String userId) {
        int count = 0;
        
        // 获取父文件夹的所有权限
        List<FileAuth> parentAuths = authRepository.findByFileId(parentId);
        if (parentAuths == null || parentAuths.isEmpty()) {
            log.info("父文件夹没有权限配置，无需继承: parentId={}", parentId);
            return 0;
        }

        // 查询所有子文件
        List<Map<String, Object>> children = fileManagerRepository.selectFileList(
            null, null, "0", null, parentId, null, 0, 10000);
        
        if (children == null || children.isEmpty()) {
            return 0;
        }

        // 为每个子文件继承权限
        for (Map<String, Object> child : children) {
            Long childId = ((Number) child.get("id")).longValue();
            String childType = (String) child.get("file_type");
            
            if ("folder".equals(childType)) {
                // 文件夹需要递归继承
                count += inheritPermissions(childId, userId);
            }
            
            // 为子文件添加继承的权限
            for (FileAuth parentAuth : parentAuths) {
                // 检查是否已有权限
                List<FileAuth> existingAuths = authRepository.findByFileId(childId);
                boolean hasAuth = existingAuths.stream()
                    .anyMatch(a -> Objects.equals(a.getAuthObjId(), parentAuth.getAuthObjId())
                                && Objects.equals(a.getAuthType(), parentAuth.getAuthType()));
                
                if (!hasAuth) {
                    FileAuth newAuth = FileAuth.builder()
                            .fileId(childId)
                            .authType(parentAuth.getAuthType())
                            .authObjId(parentAuth.getAuthObjId())
                            .authObjName(parentAuth.getAuthObjName())
                            .authObjType(parentAuth.getAuthObjType())
                            .readAuth(parentAuth.getReadAuth())
                            .downAuth(parentAuth.getDownAuth())
                            .editAuth(parentAuth.getEditAuth())
                            .delAuth(parentAuth.getDelAuth())
                            .createAuth(parentAuth.getCreateAuth())
                            .ownerAuth("0")
                            .loggerAuth(parentAuth.getLoggerAuth())
                            .inheritFlag("1")
                            .createBy(userId)
                            .createTime(LocalDateTime.now())
                            .updateBy(userId)
                            .updateTime(LocalDateTime.now())
                            .build();
                    
                    authRepository.save(newAuth);
                    count++;
                }
            }
        }
        
        return count;
    }

    /**
     * 20260904-移除继承权限
     * 当父文件夹权限变更时，可选择移除子文件的继承权限
     */
    @Transactional(rollbackFor = Exception.class)
    public int removeInheritedPermissions(Long parentId, String userId) {
        // 查询所有子文件
        List<Map<String, Object>> children = fileManagerRepository.selectFileList(
            null, null, "0", null, parentId, null, 0, 10000);
        
        if (children == null || children.isEmpty()) {
            return 0;
        }

        int count = 0;
        for (Map<String, Object> child : children) {
            Long childId = ((Number) child.get("id")).longValue();
            String childType = (String) child.get("file_type");
            
            if ("folder".equals(childType)) {
                // 递归处理子文件夹
                count += removeInheritedPermissions(childId, userId);
            }
            
            // 删除继承的权限
            count += authRepository.deleteInheritedByFileId(childId);
        }

        // 清除继承缓存
        clearInheritCache(parentId);

        log.info("移除继承权限完成: parentId={}, count={}", parentId, count);
        return count;
    }

    /**
     * 20260401-更新继承权限
     * 当父文件夹权限变更时，同步更新子文件的继承权限
     */
    @Transactional(rollbackFor = Exception.class)
    public int updateInheritedPermissions(Long parentId, String userId) {
        // 先移除旧的继承权限
        removeInheritedPermissions(parentId, userId);
        
        // 重新继承权限
        return inheritPermissions(parentId, userId);
    }

    /**
     * 20260904-获取继承链
     * 返回从根目录到指定文件的权限继承路径
     */
    public List<Long> getInheritChain(Long fileId) {
        List<Long> chain = new ArrayList<>();
        chain.add(fileId);
        
        var file = fileManagerRepository.findById(fileId);
        while (file.isPresent() && file.get().getFileParentId() != null) {
            chain.add(0, file.get().getFileParentId()); // 添加到链首
            file = fileManagerRepository.findById(file.get().getFileParentId());
        }
        
        return chain;
    }

    /**
     * 20260401-获取继承链上的所有权限
     */
    public List<FileAuth> getInheritChainAuths(Long fileId) {
        List<Long> chain = getInheritChain(fileId);
        List<FileAuth> allAuths = new ArrayList<>();
        
        for (Long chainFileId : chain) {
            List<FileAuth> auths = authRepository.findByFileId(chainFileId);
            if (auths != null) {
                allAuths.addAll(auths);
            }
        }
        
        return allAuths;
    }

    /**
     * 20260401-检查用户对文件的最终权限
     * 综合文件本身的权限和继承的权限
     */
    public Map<String, Boolean> getFinalPermissions(Long fileId, String targetUserId, String targetType) {
        Map<String, Boolean> permissions = new HashMap<>();
        permissions.put("read", false);
        permissions.put("down", false);
        permissions.put("edit", false);
        permissions.put("del", false);
        permissions.put("create", false);
        permissions.put("owner", false);
        permissions.put("logger", false);

        // 获取继承链
        List<Long> chain = getInheritChain(fileId);
        
        // 从父到子检查权限（父权限会被子权限覆盖）
        for (Long chainFileId : chain) {
            List<FileAuth> auths = authRepository.findByFileId(chainFileId);
            if (auths == null) continue;
            
            for (FileAuth auth : auths) {
                // 匹配目标用户或角色
                boolean match = false;
                if ("user".equals(auth.getAuthType()) && targetUserId.equals(auth.getAuthObjId())) {
                    match = true;
                } else if ("role".equals(auth.getAuthType()) && targetType.equals(auth.getAuthObjId())) {
                    match = true;
                } else if ("dept".equals(auth.getAuthType()) && targetType.equals(auth.getAuthObjId())) {
                    match = true;
                }
                
                if (match || "owner".equals(auth.getAuthType())) {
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
     * 20260401-批量设置继承权限
     * 为多个文件/文件夹设置继承权限
     */
    @Transactional(rollbackFor = Exception.class)
    public int batchInheritPermissions(List<Long> fileIds, String userId) {
        int total = 0;
        for (Long fileId : fileIds) {
            total += inheritPermissions(fileId, userId);
        }
        return total;
    }

    /**
     * 20260401-清除文件的所有继承权限
     * 只保留文件自身的权限
     */
    @Transactional(rollbackFor = Exception.class)
    public int clearInheritedOnly(Long fileId, String userId) {
        // ✅ R2-C 审计 C-12：清除继承权限前校验文件归属，非所有者拒绝
        var file = fileManagerRepository.findById(fileId);
        if (file.isEmpty()) {
            throw new ServiceException("文件不存在");
        }
        if (!userId.equals(String.valueOf(file.get().getCreateBy()))) {
            throw new ServiceException("无权操作该文件");
        }
        int count = authRepository.deleteInheritedByFileId(fileId);
        clearInheritCache(fileId);
        log.info("清除继承权限: fileId={}, count={}", fileId, count);
        return count;
    }

    /**
     * 20260904-检查权限（考虑继承）
     */
    public boolean checkInheritedPermission(Long fileId, String authType, String targetId, String permission) {
        // 先检查直接权限
        List<FileAuth> directAuths = authRepository.findByFileId(fileId);
        if (directAuths != null) {
            for (FileAuth auth : directAuths) {
                if (authType.equals(auth.getAuthType()) && targetId.equals(auth.getAuthObjId())) {
                    if (checkPermissionFlag(auth, permission)) {
                        return true;
                    }
                }
            }
        }
        
        // 再检查继承权限
        var file = fileManagerRepository.findById(fileId);
        if (file.isPresent()) {
            var fileLibrary = file.get();
            if (fileLibrary.getFileParentId() != null) {
                return checkInheritedPermission(fileLibrary.getFileParentId(), authType, targetId, permission);
            }
        }
        
        return false;
    }

    // ==================== 缓存管理 ====================

    /**
     * 20260401-清除继承缓存
     */
    private void clearInheritCache(Long fileId) {
        String cacheKey = INHERIT_CACHE_KEY + fileId;
        redisTemplate.delete(cacheKey);
    }

    // ==================== 工具方法 ====================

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
}
