package org.flowengine.wiki.web;

import org.flowengine.common.core.exception.ServiceException;

/**
 * 接口层雪花 ID 解析（照 answer 域 AnswerIds 先例）。
 * 20261127-chenweihua：雪花 ID 是 19 位，超 JS 最大安全整数（2^53-1），
 * 前端只能按字符串传输，路径参数一律 String 接收再还原 Long。
 * 与消费方同包（package-private），空白返回 null、非法抛业务异常。
 */
final class WikiIds {

    private WikiIds() {
    }

    static Long parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            long value = Long.parseLong(raw.trim());
            if (value <= 0) {
                throw new ServiceException("ID格式不正确");
            }
            return value;
        } catch (NumberFormatException e) {
            throw new ServiceException("ID格式不正确");
        }
    }

    static Long require(String raw, String label) {
        Long id = parse(raw);
        if (id == null) {
            throw new ServiceException(label + "不能为空");
        }
        return id;
    }
}
