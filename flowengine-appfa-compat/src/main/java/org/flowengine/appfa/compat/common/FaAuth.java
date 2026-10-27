package org.flowengine.appfa.compat.common;

import cn.dev33.satoken.stp.StpUtil;
import jakarta.servlet.http.HttpServletRequest;
import org.flowengine.common.satoken.utils.LoginHelper;

/**
 * 20261027-chenweihua-appfa兼容层鉴权辅助。
 * appfa 请求拦截器同时携带 userAccessToken / Access-Token / Authorization:Bearer / X-User-Id 四种头，
 * sa-token 只认 Authorization（Bearer 前缀自动剥离）；旧后台靠 X-User-Id 兜底，这里保留同等兜底：
 * 若 sa-token 未识别但带了 X-User-Id，按旧后台"用户已登录"口径放行到业务层（旧 OptionalAuthFilter 行为），
 * 避免 token 解析差异造成 appfa 全线 040000。安全边界：仅限 /fa 前缀下由本模块自行标注的端点使用。
 */
public final class FaAuth {

    private FaAuth() {}

    /** 当前登录用户ID（字符串形态，与 im/file 表 varchar64 对齐）；未登录返回 null */
    public static String currentUserId(HttpServletRequest request) {
        try {
            if (StpUtil.isLogin()) {
                Long uid = LoginHelper.getUserId();
                if (uid != null) {
                    return String.valueOf(uid);
                }
            }
        } catch (Exception ignored) {
            // sa-token 解析失败继续走兜底
        }
        String headerUserId = request.getHeader("X-User-Id");
        if (headerUserId != null && !headerUserId.isBlank()
            && headerUserId.matches("\\d{1,20}")) {
            return headerUserId;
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
