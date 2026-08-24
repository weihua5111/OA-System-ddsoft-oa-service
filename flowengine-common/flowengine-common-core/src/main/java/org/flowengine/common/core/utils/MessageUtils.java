package org.flowengine.common.core.utils;

import cn.hutool.core.util.StrUtil;

import java.util.Locale;
import java.util.ResourceBundle;

/**
 * 消息工具类
 * 用于获取国际化消息
 *
 * @author 陈伟华
 */
public class MessageUtils {

    private static final String BASENAME = "i18n/messages";

    private static ResourceBundle RESOURCE_BUNDLE;

    static {
        try {
            RESOURCE_BUNDLE = ResourceBundle.getBundle(BASENAME, Locale.CHINA);
        } catch (Exception e) {
            RESOURCE_BUNDLE = null;
        }
    }

    private MessageUtils() {
    }

    /**
     * 获取消息
     *
     * @param code 消息代码
     * @return 消息内容
     */
    public static String message(String code) {
        return message(code, null);
    }

    /**
     * 获取消息
     *
     * @param code 消息代码
     * @param args 参数
     * @return 消息内容
     */
    public static String message(String code, Object... args) {
        try {
            if (RESOURCE_BUNDLE != null && RESOURCE_BUNDLE.containsKey(code)) {
                String message = RESOURCE_BUNDLE.getString(code);
                return StrUtil.format(message, args);
            }
        } catch (Exception ignored) {
        }
        // 如果没有找到消息，返回代码作为默认消息
        if (args != null && args.length > 0) {
            return code + ": " + String.join(", ",
                java.util.Arrays.stream(args)
                    .map(Object::toString)
                    .toArray(String[]::new));
        }
        return code;
    }

    /**
     * 获取消息（带默认值）
     *
     * @param code 消息代码
     * @param defaultMessage 默认消息
     * @param args 参数
     * @return 消息内容
     */
    public static String message(String code, String defaultMessage, Object... args) {
        String message = message(code, args);
        return code.equals(message) ? defaultMessage : message;
    }
}
