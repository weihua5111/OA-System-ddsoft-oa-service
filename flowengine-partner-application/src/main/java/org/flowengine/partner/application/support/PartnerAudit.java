package org.flowengine.partner.application.support;

import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;

/**
 * 伙伴域登录上下文 / 审计取值工具。
 * 20261115-chenweihua：各应用服务写审计列（create_by/update_by 存登录账号）与归属默认值时
 * 统一经此取值，避免每个服务各写一份 try-catch 兜底。LoginHelper 在无登录态时抛异常，
 * 这里按「取不到给安全兜底」处理：账号兜底 system，id/部门兜底 null（由调用方决定是否拒绝）。
 */
public final class PartnerAudit {

    private PartnerAudit() {
    }

    /** 审计列 create_by/update_by 存登录账号；无登录态兜底 system */
    public static String username() {
        try {
            String username = LoginHelper.getUsername();
            return StringUtils.isNotBlank(username) ? username : "system";
        } catch (Exception e) {
            return "system";
        }
    }

    /** 当前登录人 userId，取不到返回 null */
    public static Long userId() {
        try {
            return LoginHelper.getUserId();
        } catch (Exception e) {
            return null;
        }
    }

    /** 当前登录人部门 id，取不到返回 null */
    public static Long deptId() {
        try {
            return LoginHelper.getDeptId();
        } catch (Exception e) {
            return null;
        }
    }

    /** 当前登录人部门名称，取不到返回 null */
    public static String deptName() {
        try {
            return LoginHelper.getDeptName();
        } catch (Exception e) {
            return null;
        }
    }

    /** 展示名优先昵称，回退登录账号；取不到返回 null */
    public static String nickName() {
        try {
            String nick = LoginHelper.getNickName();
            return StringUtils.isNotBlank(nick) ? nick : LoginHelper.getUsername();
        } catch (Exception e) {
            return null;
        }
    }
}