package org.flowengine.infrastructure.cache.readmodel;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.domain.readmodel.user.UserReadModel;
import org.flowengine.domain.readmodel.role.RoleReadModel;
import org.flowengine.domain.readmodel.dept.DeptReadModel;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.CachePut;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.stereotype.Component;

/**
 * 读模型缓存组件
 * <p>
 * 采用多级缓存架构：
 * - L1: Caffeine（本地热点缓存，TTL: 5分钟）
 * - L2: Redis（分布式缓存，TTL: 30分钟）
 * <p>
 * 缓存Key命名规范：{模块}:readmodel:{实体}:{标识}
 * 示例：system:readmodel:user:123
 *
 * @author 陈伟华
 * @since 2026-04-09 阶段B-任务109
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReadModelCache {

    // ==================== 用户缓存 ====================

    /**
     * 查询单个用户（缓存命中则直接返回，不查库）
     */
    @Cacheable(
            value = "system:readmodel:user",
            key = "#userId",
            unless = "#result == null"
    )
    public UserReadModel getUserById(Long userId) {
        log.debug("用户读模型缓存未命中，查库: userId={}", userId);
        return null;
    }

    /**
     * 查询单个用户（按用户名）
     */
    @Cacheable(
            value = "system:readmodel:user:username",
            key = "#userName",
            unless = "#result == null"
    )
    public UserReadModel getUserByUserName(String userName) {
        log.debug("用户读模型缓存未命中(用户名): userName={}", userName);
        return null;
    }

    /**
     * 刷新用户缓存（写入缓存）
     */
    @CachePut(value = "system:readmodel:user", key = "#user.userId")
    public UserReadModel refreshUser(UserReadModel user) {
        return user;
    }

    /**
     * 清除用户缓存
     */
    @CacheEvict(value = {"system:readmodel:user", "system:readmodel:user:username"}, key = "#userId")
    public void evictUser(Long userId) {
        log.info("清除用户读模型缓存: userId={}", userId);
    }

    // ==================== 角色缓存 ====================

    @Cacheable(
            value = "system:readmodel:role",
            key = "#roleId",
            unless = "#result == null"
    )
    public RoleReadModel getRoleById(Long roleId) {
        log.debug("角色读模型缓存未命中: roleId={}", roleId);
        return null;
    }

    @Cacheable(
            value = "system:readmodel:role:key",
            key = "#roleKey",
            unless = "#result == null"
    )
    public RoleReadModel getRoleByRoleKey(String roleKey) {
        log.debug("角色读模型缓存未命中(roleKey): roleKey={}", roleKey);
        return null;
    }

    @CacheEvict(value = {"system:readmodel:role", "system:readmodel:role:key"}, key = "#roleId")
    public void evictRole(Long roleId) {
        log.info("清除角色读模型缓存: roleId={}", roleId);
    }

    // ==================== 部门缓存 ====================

    @Cacheable(
            value = "system:readmodel:dept",
            key = "#deptId",
            unless = "#result == null"
    )
    public DeptReadModel getDeptById(Long deptId) {
        log.debug("部门读模型缓存未命中: deptId={}", deptId);
        return null;
    }

    @CacheEvict(value = "system:readmodel:dept", key = "#deptId")
    public void evictDept(Long deptId) {
        log.info("清除部门读模型缓存: deptId={}", deptId);
    }
}
