package org.flowengine.admin.application.service;


import org.flowengine.common.redis.utils.RedisUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.system.menu.domain.SysMenuExtend;
import org.flowengine.system.menu.mapper.SysMenuExtendMapper;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.CompletableFuture;

/**
 * 菜单验证服务 - 高性能实现
 * 
 * <p>
 * 功能:
 * <ul>
 *   <li>密码验证: BCrypt密码匹配</li>
 *   <li>用户验证: 指定用户ID列表</li>
 *   <li>部门验证: 指定部门ID列表</li>
 *   <li>角色验证: 指定角色ID列表</li>
 *   <li>验证缓存: Redis分布式缓存</li>
 *   <li>批量验证: 虚拟线程并行处理</li>
 * </ul>
 * 
 * <p>
 * 优化策略:
 * <ul>
 *   <li>先查缓存，减少数据库访问</li>
 *   <li>批量验证使用虚拟线程并行</li>
 *   <li>Redis分布式缓存，支持多实例</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SysMenuVerifyService {

    private final SysMenuExtendMapper menuExtendMapper;
    private final RedisTemplate<String, Object> redisTemplate;
    private final PasswordEncoder passwordEncoder;
    
    private static final String VERIFY_CACHE_PREFIX = "menu:verify:";
    
    /**
     * 密码验证
     *
     * @param menuId 菜单ID
     * @param password 密码
     * @param userId 用户ID
     * @return 是否验证通过
     */
    public boolean verifyByPassword(Long menuId, String password, Long userId) {
        // 1. 检查缓存
        String cacheKey = VERIFY_CACHE_PREFIX + menuId + ":" + userId;
        Boolean cached = redisTemplate.hasKey(cacheKey);
        if (Boolean.TRUE.equals(cached)) {
            log.debug("密码验证缓存命中, menuId={}, userId={}", menuId, userId);
            return true;
        }
        
        // 2. 查询验证配置
        SysMenuExtend config = menuExtendMapper.selectByMenuId(menuId);
        if (config == null || config.getVerifyType() == null || config.getVerifyType() != 1) {  // 1 = PASSWORD
            return true; // 无需验证
        }
        
        // 3. BCrypt密码匹配
        String storedPassword = config.getVerifyPassword();
        if (storedPassword == null || storedPassword.isEmpty()) {
            return true; // 未设置密码，无需验证
        }
        
        boolean matches = passwordEncoder.matches(password, storedPassword);
        if (matches) {
            // 4. 写入缓存
            int cacheMinutes = config.getVerifyCacheMinutes() != null ? config.getVerifyCacheMinutes() : 30;
            redisTemplate.opsForValue().set(cacheKey, "1", Duration.ofMinutes(cacheMinutes));
            log.debug("密码验证通过, 写入缓存, menuId={}, userId={}", menuId, userId);
        }
        
        return matches;
    }
    
    /**
     * 用户验证
     */
    public boolean verifyByUser(Long menuId, Long userId) {
        String cacheKey = VERIFY_CACHE_PREFIX + menuId + ":user:" + userId;
        Boolean cached = redisTemplate.hasKey(cacheKey);
        if (Boolean.TRUE.equals(cached)) {
            return true;
        }
        
        SysMenuExtend config = menuExtendMapper.selectByMenuId(menuId);
        if (config == null || config.getVerifyType() == null || config.getVerifyType() != SysMenuExtend.VerifyType.USER) {
            return true;
        }
        
        String userIds = config.getVerifyUserIds();
        if (userIds == null || userIds.isEmpty()) {
            return false;
        }
        
        boolean allowed = containsId(userIds, userId);
        if (allowed) {
            int cacheMinutes = config.getVerifyCacheMinutes() != null ? config.getVerifyCacheMinutes() : 30;
            redisTemplate.opsForValue().set(cacheKey, "1", Duration.ofMinutes(cacheMinutes));
        }
        
        return allowed;
    }
    
    /**
     * 部门验证
     */
    public boolean verifyByDept(Long menuId, Long deptId) {
        String cacheKey = VERIFY_CACHE_PREFIX + menuId + ":dept:" + deptId;
        Boolean cached = redisTemplate.hasKey(cacheKey);
        if (Boolean.TRUE.equals(cached)) {
            return true;
        }
        
        SysMenuExtend config = menuExtendMapper.selectByMenuId(menuId);
        if (config == null || config.getVerifyType() == null || config.getVerifyType() != SysMenuExtend.VerifyType.DEPT) {
            return true;
        }
        
        String deptIds = config.getVerifyDeptIds();
        if (deptIds == null || deptIds.isEmpty()) {
            return false;
        }
        
        boolean allowed = containsId(deptIds, deptId);
        if (allowed) {
            int cacheMinutes = config.getVerifyCacheMinutes() != null ? config.getVerifyCacheMinutes() : 30;
            redisTemplate.opsForValue().set(cacheKey, "1", Duration.ofMinutes(cacheMinutes));
        }
        
        return allowed;
    }
    
    /**
     * 角色验证
     */
    public boolean verifyByRole(Long menuId, List<Long> roleIds) {
        if (roleIds == null || roleIds.isEmpty()) {
            return false;
        }
        
        String cacheKey = VERIFY_CACHE_PREFIX + menuId + ":roles:" + String.join(",", roleIds.stream().map(String::valueOf).toList());
        Boolean cached = redisTemplate.hasKey(cacheKey);
        if (Boolean.TRUE.equals(cached)) {
            return true;
        }
        
        SysMenuExtend config = menuExtendMapper.selectByMenuId(menuId);
        if (config == null || config.getVerifyType() == null || config.getVerifyType() != SysMenuExtend.VerifyType.ROLE) {
            return true;
        }
        
        String allowRoleIds = config.getVerifyRoleIds();
        if (allowRoleIds == null || allowRoleIds.isEmpty()) {
            return false;
        }
        
        // 检查是否有交集
        Set<Long> allowSet = new HashSet<>();
        for (String id : allowRoleIds.split(",")) {
            try {
                allowSet.add(Long.parseLong(id.trim()));
            } catch (NumberFormatException ignored) {
                // 忽略无效ID
            }
        }
        
        boolean allowed = roleIds.stream().anyMatch(allowSet::contains);
        if (allowed) {
            int cacheMinutes = config.getVerifyCacheMinutes() != null ? config.getVerifyCacheMinutes() : 30;
            redisTemplate.opsForValue().set(cacheKey, "1", Duration.ofMinutes(cacheMinutes));
        }
        
        return allowed;
    }
    
    /**
     * 批量验证 - 高性能接口
     *
     * @param menuIds 菜单ID列表
     * @param userId 用户ID
     * @param deptId 部门ID
     * @param roleIds 角色ID列表
     * @return 菜单ID -> 是否验证通过
     */
    public Map<Long, Boolean> batchVerifyStatus(List<Long> menuIds, Long userId, Long deptId, List<Long> roleIds) {
        Map<Long, Boolean> result = new ConcurrentHashMap<>();
        
        if (menuIds == null || menuIds.isEmpty()) {
            return result;
        }
        
        // 使用虚拟线程并行验证
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<CompletableFuture<Void>> futures = menuIds.stream()
                    .map(menuId -> CompletableFuture.runAsync(() -> {
                        boolean verified = true;
                        // 用户验证
                        verified = verified && verifyByUser(menuId, userId);
                        // 部门验证
                        verified = verified && verifyByDept(menuId, deptId);
                        // 角色验证
                        verified = verified && verifyByRole(menuId, roleIds);
                        result.put(menuId, verified);
                    }, executor))
                    .toList();
            
            CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();
        } catch (Exception e) {
            log.error("批量验证失败", e);
        }
        
        return result;
    }
    
    /**
     * 获取验证状态
     */
    public VerifyStatusVO getVerifyStatus(Long menuId, Long userId, Long deptId, List<Long> roleIds) {
        VerifyStatusVO vo = new VerifyStatusVO();
        vo.setMenuId(menuId);
        vo.setUserId(userId);
        
        SysMenuExtend config = menuExtendMapper.selectByMenuId(menuId);
        if (config == null || config.getVerifyType() == null || config.getVerifyType() == SysMenuExtend.VerifyType.NONE) {
            vo.setNeedVerify(false);
            vo.setVerifyType(0);
            return vo;
        }
        
        vo.setNeedVerify(true);
        vo.setVerifyType(config.getVerifyType());
        
        switch (config.getVerifyType()) {
            case SysMenuExtend.VerifyType.PASSWORD -> {
                vo.setVerified(verifyByPassword(menuId, "", userId));
            }
            case SysMenuExtend.VerifyType.USER -> {
                vo.setVerified(verifyByUser(menuId, userId));
            }
            case SysMenuExtend.VerifyType.DEPT -> {
                vo.setVerified(verifyByDept(menuId, deptId));
            }
            case SysMenuExtend.VerifyType.ROLE -> {
                vo.setVerified(verifyByRole(menuId, roleIds));
            }
            default -> {
                vo.setNeedVerify(false);
                vo.setVerified(true);
            }
        }
        
        return vo;
    }
    
    /**
     * 清除验证缓存
     */
    public void clearVerifyCache(Long menuId, Long userId) {
        String pattern = VERIFY_CACHE_PREFIX + menuId + "*";
        Set<String> keys = RedisUtils.keys(pattern);
        if (keys != null && !keys.isEmpty()) {
            redisTemplate.delete(keys);
            log.info("清除验证缓存, menuId={}, keys={}", menuId, keys.size());
        }
    }
    
    /**
     * 清除所有验证缓存
     */
    public void clearAllVerifyCache() {
        String pattern = VERIFY_CACHE_PREFIX + "*";
        Set<String> keys = RedisUtils.keys(pattern);
        if (keys != null && !keys.isEmpty()) {
            redisTemplate.delete(keys);
            log.info("清除所有验证缓存, keys={}", keys.size());
        }
    }
    
    private boolean containsId(String ids, Long id) {
        if (ids == null || ids.isEmpty() || id == null) {
            return false;
        }
        return Arrays.stream(ids.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .anyMatch(s -> s.equals(String.valueOf(id)));
    }
    
    /**
     * 验证状态VO
     */
    @lombok.Data
    public static class VerifyStatusVO {
        private Long menuId;
        private Long userId;
        private Boolean needVerify;
        private Integer verifyType;
        private Boolean verified;
    }
}
