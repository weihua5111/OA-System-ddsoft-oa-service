package org.flowengine.common.core.constant;

/**
 * Global constants for Redis keys
 *
 * @author 陈伟华
 * @since JDK 25
 */
public class GlobalConstants {
    /** Captcha code Redis key prefix */
    public static final String CAPTCHA_CODE_KEY = "captcha_codes:";
    /** Global Redis key prefix */
    public static final String GLOBAL_REDIS_KEY = "global_config:";
    /** Social auth code Redis key prefix */
    public static final String SOCIAL_AUTH_CODE_KEY = "social:auth:code:";
    /** Rate limit Redis key prefix */
    public static final String RATE_LIMIT_KEY = "ratelimit:";
    /** Repeat submit Redis key prefix */
    public static final String REPEAT_SUBMIT_KEY = "repeat_submit:";
}
