package org.flowengine.common.core.constant;

/**
 * 通用常量
 *
 * @author 陈伟华
 * @since JDK 25
 */
public class Constants {

    /**
     * UTF-8 字符集
     */
    public static final String UTF8 = "UTF-8";

    /**
     * GBK 字符集
     */
    public static final String GBK = "GBK";

    /**
     * 成功标记
     */
    public static final Integer SUCCESS = 200;

    /**
     * 失败标记
     */
    public static final Integer FAIL = 500;

    /**
     * 登录成功状态
     */
    public static final String LOGIN_SUCCESS = "0";

    /**
     * 登录失败状态
     */
    public static final String LOGIN_FAIL = "1";

    /**
     * 登录成功
     */
    public static final String LOGIN_SUCCESS_MSG = "Success";

    /**
     * 登录失败
     */
    public static final String LOGIN_FAIL_MSG = "user password error";

    /**
     * 注销
     */
    public static final String LOGOUT = "logout";

    /**
     * 注册
     */
    public static final String REGISTER = "register";

    /**
     * 登录
     */
    public static final String LOGIN = "login";

    /**
     * 令牌
     */
    public static final String TOKEN = "token";

    /**
     * 令牌前缀
     */
    public static final String TOKEN_PREFIX = "Bearer ";

    /**
     * 令牌属性
     */
    public static final String TOKEN_ATTRIBUTE = "token";

    /**
     * 用户名
     */
    public static final String USERNAME = "username";

    /**
     * 用户信息
     */
    public static final String USER_INFO = "user_info";

    /**
     * 用户ID
     */
    public static final String USERID = "userid";

    /**
     * 部门ID
     */
    public static final String DEPT_ID = "deptid";

    /**
     * 部门父ID
     */
    public static final String PARENT_ID = "parentid";

    /**
     * 角色ID
     */
    public static final String ROLE_ID = "roleid";

    /**
     * 角色权限
     */
    public static final String ROLE_PERMISSIONS = "role_permission";

    /**
     * 登录用户权限
     */
    public static final String LOGIN_USER_KEY = "login_user_key";

    /**
     * 验证码
     */
    public static final String CAPTCHA_CODE_KEY = "captcha_codes:";

    /**
     * 验证码有效期（默认5分钟）
     * 20260511-陈伟华-修复：验证码2分钟太短，用户还没填完表单就过期了
     */
    public static final int CAPTCHA_EXPIRATION = 5;

    /**
     * 令牌有效期（默认30分钟）
     */
    public static final int EXPIRATION = 30 * 60;

    /**
     * 令牌有效期标识
     */
    public static final String EXPIRATION_KEY = "expiration";

    /**
     * 授权信息
     */
    public static final String AUTHORIZATION = "Authorization";

    /**
     * 令牌
     */
    public static final String ACCESS_TOKEN = "access_token";

    /**
     * 刷新令牌
     */
    public static final String REFRESH_TOKEN = "refresh_token";

    /**
     * 过期时间
     */
    public static final Long MILLIS_SECOND = 1000L;

    /**
     * 过期时间
     */
    public static final Long MILLIS_MINUTE = 60 * MILLIS_SECOND;

    /**
     * 登录限制
     */
    public static final Long MILLIS_MINUTE_TEN = 20 * 60 * 1000L;

    /**
     * 加密标识
     */
    public static final String ENCRYPT_HEADER = "encrypt";

    /**
     * 分隔符
     */
    public static final String SEPARATOR = ",";

    /**
     * HTTP协议
     */
    public static final String HTTP = "http://";

    /**
     * HTTPS协议
     */
    public static final String HTTPS = "https://";

    /**
     * 顶级父部门ID
     */
    public static final Long TOP_PARENT_ID = 0L;

    /**
     * www前缀
     */
    public static final String WWW = "www.";
}
