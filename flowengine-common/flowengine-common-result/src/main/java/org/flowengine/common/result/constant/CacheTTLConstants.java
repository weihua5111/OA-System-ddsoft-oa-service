package org.flowengine.common.result.constant;

/**
 * 缓存 TTL 常量
 *
 * @author 陈伟华
 */
public class CacheTTLConstants {

    public static final long DEFAULT_CACHE_TTL_SECONDS = 300;

    public static final long SHORT_CACHE_TTL_SECONDS = 60;

    public static final long LONG_CACHE_TTL_SECONDS = 3600;

    public static final long EXTRA_LONG_CACHE_TTL_SECONDS = 86400;

    private CacheTTLConstants() {
    }
}
