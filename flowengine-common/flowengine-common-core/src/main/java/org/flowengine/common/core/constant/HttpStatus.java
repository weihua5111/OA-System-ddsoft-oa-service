package org.flowengine.common.core.constant;

/**
 * HTTP 状态码
 *
 * @author 陈伟华
 * @since JDK 25
 */
public class HttpStatus {

    /* 成功 */
    public static final int OK = 200;
    public static final int CREATED = 201;
    public static final int ACCEPTED = 202;
    public static final int NO_CONTENT = 204;

    /* 重定向 */
    public static final int MOVED_PERMANENTLY = 301;
    public static final int FOUND = 302;
    public static final int SEE_OTHER = 303;
    public static final int NOT_MODIFIED = 304;
    public static final int TEMPORARY_REDIRECT = 307;

    /* 客户端错误 */
    public static final int BAD_REQUEST = 400;
    public static final int UNAUTHORIZED = 401;
    public static final int PAYMENT_REQUIRED = 402;
    public static final int FORBIDDEN = 403;
    public static final int NOT_FOUND = 404;
    public static final int METHOD_NOT_ALLOWED = 405;
    public static final int NOT_ACCEPTABLE = 406;
    public static final int PROXY_AUTHENTICATION_REQUIRED = 407;
    public static final int REQUEST_TIMEOUT = 408;
    public static final int CONFLICT = 409;
    public static final int GONE = 410;
    public static final int LENGTH_REQUIRED = 411;
    public static final int PRECONDITION_FAILED = 412;
    public static final int PAYLOAD_TOO_LARGE = 413;
    public static final int URI_TOO_LONG = 414;
    public static final int UNSUPPORTED_MEDIA_TYPE = 415;
    public static final int RANGE_NOT_SATISFIABLE = 416;
    public static final int EXPECTATION_FAILED = 417;
    public static final int UNPROCESSABLE_ENTITY = 422;
    public static final int LOCKED = 423;
    public static final int FAILED_DEPENDENCY = 424;
    public static final int TOO_EARLY = 425;
    public static final int UPGRADE_REQUIRED = 426;
    public static final int PRECONDITION_REQUIRED = 428;
    public static final int TOO_MANY_REQUESTS = 429;

    /* 服务端错误 */
    public static final int INTERNAL_SERVER_ERROR = 500;
    public static final int NOT_IMPLEMENTED = 501;
    public static final int BAD_GATEWAY = 502;
    public static final int SERVICE_UNAVAILABLE = 503;
    public static final int GATEWAY_TIMEOUT = 504;
    public static final int HTTP_VERSION_NOT_SUPPORTED = 505;
    public static final int VARIANT_ALSO_NEGOTIATES = 506;
    public static final int INSUFFICIENT_STORAGE = 507;
    public static final int LOOP_DETECTED = 508;
    public static final int NOT_EXTENDED = 510;
    public static final int NETWORK_AUTHENTICATION_REQUIRED = 511;

    /**
     * 业务操作成功码
     */
    public static final int SUCCESS = 200;

    /**
     * 登录成功
     */
    public static final int LOGIN_SUCCESS = 200;

    /**
     * 注销成功
     */
    public static final int LOGOUT_SUCCESS = 200;

    /**
     * 未认证
     */
    public static final int UNAUTHORIZED_CODE = 401;

    /**
     * 登录失败
     */
    public static final int LOGIN_FAIL = 601;

    /**
     * 权限不足
     */
    public static final int FORBIDDEN_CODE = 403;

    /**
     * 系统内部错误
     */
    public static final int ERROR = 500;

    /**
     * 业务异常
     */
    public static final int FAIL = 500;

    /**
     * 未找到
     */
    public static final int NOT_FOUND_CODE = 404;

    /**
     * 验证码错误
     */
    public static final int CAPTCHA_ERROR = 600;

    /**
     * 验证码过期
     */
    public static final int CAPTCHA_EXPIRE = 601;

    private HttpStatus() {
    }
}
