package org.flowengine.system.service;

import org.flowengine.system.domain.bo.SysTenantBo;
import org.flowengine.system.domain.bo.SysTenantPackageBo;

import java.util.Map;

/**
 * 租户治理 Action 端口（D0-01-01）。
 *
 * <p>传统 Controller 与 AI Action Mesh 共用同一组动作；实现由装配层提供，
 * system 模块只依赖本端口，避免向基础设施/事件实现反向依赖。</p>
 */
public interface TenantGovernanceActionPort {

    /** 查询租户对象 + 配额 + 实时用量（platform.tenant.query） */
    Map<String, Object> queryTenant(Long id, String tenantId);

    /** 创建租户并初始化配额、写事件（platform.tenant.create） */
    Map<String, Object> createTenant(SysTenantBo bo);

    /** 修改租户基本资料（platform.tenant.update） */
    Map<String, Object> updateTenant(SysTenantBo bo);

    /** 启停租户（platform.tenant.status） */
    Map<String, Object> changeTenantStatus(SysTenantBo bo);

    /** 切换超级管理员的动态租户上下文（platform.tenant.switch） */
    Map<String, Object> switchTenant(String tenantId);

    /** 保存租户套餐（platform.package.save） */
    Map<String, Object> savePackage(SysTenantPackageBo bo);

    /** 启停租户套餐（platform.package.status） */
    Map<String, Object> changePackageStatus(SysTenantPackageBo bo);

    /** 同步租户套餐菜单（platform.package.sync） */
    Map<String, Object> syncTenantPackage(String tenantId, Long packageId);

    /** 查询租户配额与用量（platform.quota.get） */
    Map<String, Object> getQuota(String tenantId);

    /** 调整租户配额并同步用户名额（platform.quota.update） */
    Map<String, Object> updateQuota(String tenantId, Long maxUsers, Long maxStorageMb,
                                    Long monthlyAiTokens, Integer rateLimitPerMinute);
}