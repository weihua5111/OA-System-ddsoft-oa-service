package org.flowengine.wiki.application.support;

import org.flowengine.common.core.exception.ServiceException;

/**
 * 字符串 id → Long 的解析。
 * 20261127-chenweihua：雪花 id 在前后端一律以字符串传输，入参因此是 String；
 * 格式非法统一抛业务异常（可读、可定位），不把 NumberFormatException 漏到接口层。
 */
public final class WikiIdText {

    private WikiIdText() {
    }

    /** 空/null 返回 null（可选参数）；非数字或非正数抛业务异常 */
    public static Long parse(String raw, String label) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            long value = Long.parseLong(raw.trim());
            if (value <= 0) {
                throw new ServiceException(label + "格式不正确");
            }
            return value;
        } catch (NumberFormatException e) {
            throw new ServiceException(label + "格式不正确");
        }
    }

    /** 必填版本（空值直接拒绝） */
    public static Long require(String raw, String label) {
        Long id = parse(raw, label);
        if (id == null) {
            throw new ServiceException(label + "不能为空");
        }
        return id;
    }
}
