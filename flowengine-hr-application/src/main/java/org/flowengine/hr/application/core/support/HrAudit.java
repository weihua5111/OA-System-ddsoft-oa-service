package org.flowengine.hr.application.core.support;

import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;

/**
 * 人事域登录上下文 / 审计取值工具（照 partner PartnerAudit 同构）。
 * 20261117-chenweihua：hr 审计列 create_by/update_by 存登录用户 id 字符串（需求说明口径），
 * 必须经 LoginHelper.getUserIdStr() —— 禁 String.valueOf(getUserId())，无登录态会变 "null"。
 * 无登录态（定时任务/系统副作用）兜底 system；操作人展示名取昵称回退账号。
 */
public final class HrAudit {

    private HrAudit() {
    }

    /** 审计列 create_by/update_by 存登录用户 id 字符串；无登录态兜底 system */
    public static String userIdStr() {
        try {
            String userId = LoginHelper.getUserIdStr();
            return StringUtils.isNotBlank(userId) ? userId : "system";
        } catch (Exception e) {
            return "system";
        }
    }

    /** 操作人展示名：优先昵称，回退登录账号，再兜底 system（change_log.operator 用） */
    public static String nickName() {
        try {
            String nick = LoginHelper.getNickName();
            if (StringUtils.isNotBlank(nick)) {
                return nick;
            }
            String username = LoginHelper.getUsername();
            return StringUtils.isNotBlank(username) ? username : "system";
        } catch (Exception e) {
            return "system";
        }
    }
}