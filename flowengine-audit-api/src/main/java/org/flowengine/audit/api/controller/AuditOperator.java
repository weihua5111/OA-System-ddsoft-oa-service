package org.flowengine.audit.api.controller;

import org.flowengine.common.satoken.utils.LoginHelper;

/**
 * 审计操作人解析：写操作的 created_by/updated_by 与操作留痕统一取当前登录用户。
 */
final class AuditOperator {

    private AuditOperator() {
    }

    static String name() {
        try {
            String username = LoginHelper.getUsername();
            return username == null || username.isBlank() ? "system" : username;
        } catch (Exception e) {
            return "system";
        }
    }
}