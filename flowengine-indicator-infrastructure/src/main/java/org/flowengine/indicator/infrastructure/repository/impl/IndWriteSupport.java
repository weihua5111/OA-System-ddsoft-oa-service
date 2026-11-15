package org.flowengine.indicator.infrastructure.repository.impl;

import org.flowengine.common.satoken.utils.LoginHelper;

import java.time.LocalDateTime;

/**
 * 20261115-chenweihua
 * 写侧公共戳记：租户/操作人/时间。
 * 为什么显式 setTenantId：PlusTenantLineHandler.ignoreInsert 在 INSERT 已含 tenant_id 列时
 * 返回 true（不再自动补租户），PO 带 tenantId 字段就必须自己赋值，否则落 null 违反 NOT NULL。
 * LoginHelper.getTenantId 从 Redis 登录态读、异常静默返回 null，故兜底默认租户（OKR 先例同口径）。
 * 指标 PO 不继承 BaseEntity 也无 @TableField(fill) 注解，InjectionMetaObjectHandler 不会自动填充，
 * 审计四字段同样在此显式赋值。
 */
final class IndWriteSupport {

    static final String NOT_DELETED = "0";
    static final String DELETED = "1";
    private static final String DEFAULT_TENANT = "000000";

    private IndWriteSupport() {
    }

    static String tenantId() {
        try {
            String tenant = LoginHelper.getTenantId();
            return tenant != null && !tenant.isBlank() ? tenant : DEFAULT_TENANT;
        } catch (Exception e) {
            return DEFAULT_TENANT;
        }
    }

    /** 当前登录用户 id；未登录返回 null（写端点有权限注解兜底，这里不阻断） */
    static Long userId() {
        try {
            return LoginHelper.getUserId();
        } catch (Exception e) {
            return null;
        }
    }

    static LocalDateTime now() {
        return LocalDateTime.now();
    }
}