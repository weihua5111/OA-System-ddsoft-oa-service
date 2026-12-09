package org.flowengine.infrastructure.im.config;

public class ImRedisConfig {
    public static final long SESSION_TTL_SECONDS = 1800L;
    public static final long MESSAGE_TTL_SECONDS = 3600L;
    public static final String CACHE_MONITORING = "im:monitoring:";
    public static final String CACHE_KEY_PREFIX = "im:cache:";
}
