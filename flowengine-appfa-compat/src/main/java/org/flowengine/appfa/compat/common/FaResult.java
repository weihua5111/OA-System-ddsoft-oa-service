package org.flowengine.appfa.compat.common;

import java.util.LinkedHashMap;

/**
 * 20261027-chenweihua-appfa兼容层统一返回体。
 * 复刻 srjeeping 旧后台 Result 的 JSON 形状（{success,code,message,data,pageNo,pageSize,totalCount}）：
 * appfa 全站以 code==="0"（字符串）判成功，与 oa-service 原生 R{code:200} 不互通，故单独成类；
 * 继承 LinkedHashMap 模拟旧 Result（本身即 Map，序列化只输出 put 过的键，未用字段不出现在 JSON 里）。
 */
public class FaResult extends LinkedHashMap<String, Object> {

    private static final long serialVersionUID = 1L;

    public static final String CODE_SUCCESS = "0";
    public static final String CODE_NOT_LOGIN = "040000";

    public FaResult() {
        put("success", true);
        put("code", CODE_SUCCESS);
        put("message", "成功");
    }

    public static FaResult ok() {
        return new FaResult();
    }

    public static FaResult ok(Object data) {
        FaResult r = new FaResult();
        r.put("data", data);
        return r;
    }

    public static FaResult fail(String code, String message) {
        FaResult r = new FaResult();
        r.put("success", false);
        r.put("code", code);
        r.put("message", message);
        return r;
    }

    public static FaResult fail(String message) {
        return fail("110000", message);
    }

    /** 未登录/登录过期：appfa 拦截器据此触发自动重登或跳登录页 */
    public static FaResult notLogin(String message) {
        return fail(CODE_NOT_LOGIN, message);
    }

    public FaResult data(Object data) {
        put("data", data);
        return this;
    }

    public FaResult page(int pageNo, int pageSize, long totalCount) {
        put("pageNo", pageNo);
        put("pageSize", pageSize);
        put("totalCount", totalCount);
        return this;
    }

    public FaResult message(String message) {
        put("message", message);
        return this;
    }

    public FaResult field(String key, Object value) {
        put(key, value);
        return this;
    }
}
