package org.flowengine.common.redis.handler;

/**
 * Redis Key前缀处理器
 *
 * @author 陈伟华
 */
public class KeyPrefixHandler {

    private final String keyPrefix;

    public KeyPrefixHandler(String keyPrefix) {
        this.keyPrefix = keyPrefix;
    }

    /**
     * 增加前缀
     */
    public String map(String name) {
        return keyPrefix + name;
    }

    /**
     * 去除前缀
     */
    public String unmap(String name) {
        if (name != null && name.startsWith(keyPrefix)) {
            return name.substring(keyPrefix.length());
        }
        return name;
    }
}
