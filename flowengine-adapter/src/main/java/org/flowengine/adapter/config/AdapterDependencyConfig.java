package org.flowengine.adapter.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Configuration;

/**
 * 适配器层依赖注入配置
 *
 * 20260409-ChenWeihua-重构：已删除 User/Role/Dept/Menu 实体
 * flowengine-domain 中不再包含这些实体，已迁移至 flowengine-system
 * 防腐层适配器也已删除，此配置暂时保留空壳
 *
 * @author 陈伟华
 * @date 2026-04-09
 */
@Slf4j
@Configuration
public class AdapterDependencyConfig {

    /**
     * 配置默认仓储适配器
     *
     * 20260409-ChenWeihua-重构：User/Role/Dept 已迁移至 flowengine-system
     * 原有的 flowengine-domain 聚合根仓储配置已移除
     */
    // @Bean
    // public RepositoryAdapterConfig repositoryAdapterConfig(...) { ... }

    /**
     * 配置用户防腐层适配器
     *
     * 20260409-ChenWeihua-重构：UserAdapter 已删除，User 实体已迁移至 flowengine-system
     */
    // @Bean
    // public UserAdapterConfig userAdapterConfig(UserAdapter userAdapter) { ... }

    /**
     * 配置部门防腐层适配器
     *
     * 20260409-ChenWeihua-重构：DeptAdapter 已删除，Dept 实体已迁移至 flowengine-system
     */
    // @Bean
    // public DeptAdapterConfig deptAdapterConfig(DeptAdapter deptAdapter) { ... }

    /**
     * 配置角色防腐层适配器
     *
     * 20260409-ChenWeihua-重构：RoleAdapter 已删除，Role 实体已迁移至 flowengine-system
     */
    // @Bean
    // public RoleAdapterConfig roleAdapterConfig(RoleAdapter roleAdapter) { ... }
}
