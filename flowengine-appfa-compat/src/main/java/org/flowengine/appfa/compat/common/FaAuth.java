package org.flowengine.appfa.compat.common;

import cn.dev33.satoken.stp.StpUtil;
import jakarta.servlet.http.HttpServletRequest;
import org.flowengine.common.satoken.utils.LoginHelper;

/**
 * 20261027-chenweihua-appfa兼容层鉴权辅助。
 * 20261028-安全整改（BUG-002，审计 P0）：不再信任 X-User-Id 请求头。
 * 原实现「sa-token 未识别但带了 X-User-Id 即按已登录放行」被攻击者利用——
 * 匿名请求自行伪造 X-User-Id 即可冒充任意用户读取消息/资料（已实测复现）。
 * 现只认 Sa-Token 会话：移动端登录后统一以 Authorization: Bearer <tokenValue> 回访，
 * X-User-Id 仅作冗余头存在，不再作为身份来源。
 */
public final class FaAuth {

    private FaAuth() {}

    /** 当前登录用户ID（字符串形态，与 im/file 表 varchar64 对齐）；未登录返回 null。
     *  仅以 Sa-Token 会话为准，忽略任何请求头身份声明。 */
    public static String currentUserId(HttpServletRequest request) {
        try {
            if (StpUtil.isLogin()) {
                Long uid = LoginHelper.getUserId();
                if (uid != null) {
                    return String.valueOf(uid);
                }
            }
        } catch (Exception ignored) {
            // sa-token 解析失败按未登录处理
        }
        return null;
    }

    /** 分页参数解析（对齐旧后台 pageNo/pageSize 默认值） */
    public static int pageNo(Integer v) {
        return v == null || v < 1 ? 1 : v;
    }

    public static int pageSize(Integer v, int dft) {
        return v == null || v < 1 ? dft : Math.min(v, 200);
    }
}
