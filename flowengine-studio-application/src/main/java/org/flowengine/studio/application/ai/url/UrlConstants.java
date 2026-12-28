package org.flowengine.studio.application.ai.url;

import java.util.List;

/**
 * 20261227-chenweihua STUDIO-AI-22：URL 抓取与网页复刻常量（安全上限/错误码/视口）。
 * 与 spec/studio/url-protocol/v1.json 保持一致。
 */
public final class UrlConstants {

    private UrlConstants() {
    }

    public static final String PROTOCOL_VERSION = "1.0";
    public static final String SIR_VERSION = "1.0";

    /** 视口：主视口 1440×900，另抓 768/390 多视口（对齐 AI-24 夹具 fx-url-1440-light）。 */
    public static final int VIEWPORT_WIDTH = 1440;
    public static final int VIEWPORT_HEIGHT = 900;
    public static final int TABLET_WIDTH = 768;
    public static final int MOBILE_WIDTH = 390;

    /** 允许协议（顺序确定：配置视图 allowedSchemes 按 http、https 输出，避免无序 Set 造成响应不稳定）。 */
    public static final List<String> ALLOWED_SCHEMES = List.of("http", "https");
    public static final List<Integer> VIEWPORTS = List.of(1440, 768, 390);

    /** 错误码（与 spec/studio/url-protocol/v1.json enums.errorCode 一致）。 */
    public static final String ERR_BAD_REQUEST = "URL_BAD_REQUEST";
    public static final String ERR_TENANT_DISABLED = "URL_TENANT_DISABLED";
    public static final String ERR_INVALID_URL = "URL_INVALID_URL";
    public static final String ERR_SCHEME_NOT_ALLOWED = "URL_SCHEME_NOT_ALLOWED";
    public static final String ERR_USERINFO_NOT_ALLOWED = "URL_USERINFO_NOT_ALLOWED";
    public static final String ERR_INVALID_HOST = "URL_INVALID_HOST";
    public static final String ERR_HOST_NOT_PUBLIC = "URL_HOST_NOT_PUBLIC";
    public static final String ERR_PORT_NOT_ALLOWED = "URL_PORT_NOT_ALLOWED";
    public static final String ERR_DOMAIN_NOT_ALLOWED = "URL_DOMAIN_NOT_ALLOWED";
    public static final String ERR_BLOCKED_PRIVATE_ADDRESS = "URL_BLOCKED_PRIVATE_ADDRESS";
    public static final String ERR_DNS_FAILED = "URL_DNS_FAILED";
    public static final String ERR_ROBOTS_DISALLOWED = "URL_ROBOTS_DISALLOWED";
    public static final String ERR_TOO_MANY_REDIRECTS = "URL_TOO_MANY_REDIRECTS";
    public static final String ERR_HTTP_STATUS = "URL_HTTP_STATUS";
    public static final String ERR_AUTH_REQUIRED = "URL_AUTH_REQUIRED";
    public static final String ERR_DOWNLOAD_BLOCKED = "URL_DOWNLOAD_BLOCKED";
    public static final String ERR_UNSUPPORTED_CONTENT_TYPE = "URL_UNSUPPORTED_CONTENT_TYPE";
    public static final String ERR_RESPONSE_TOO_LARGE = "URL_RESPONSE_TOO_LARGE";
    public static final String ERR_TIMEOUT = "URL_TIMEOUT";
    public static final String ERR_NETWORK_ERROR = "URL_NETWORK_ERROR";
    public static final String ERR_CAPTURE_FAILED = "URL_CAPTURE_FAILED";
    public static final String ERR_BROWSER_UNAVAILABLE = "URL_BROWSER_UNAVAILABLE";
    public static final String ERR_SCRIPT_MISSING = "URL_SCRIPT_MISSING";
    public static final String ERR_CANCELLED = "URL_CANCELLED";
    public static final String ERR_BUSY = "URL_BUSY";
    public static final String ERR_RUN_NOT_FOUND = "URL_RUN_NOT_FOUND";
    public static final String ERR_SIR_INVALID = "SIR_INVALID_JSON";
    public static final String ERR_VALIDATION_FAILED = "VALIDATION_FAILED";
    public static final String ERR_UNSAFE_OUTPUT = "UNSAFE_OUTPUT";
    public static final String ERR_RENDER_FAILED = "RENDER_FAILED";
    public static final String ERR_INTERNAL = "URL_INTERNAL_ERROR";

    public static final List<String> ERROR_CODES = List.of(
            ERR_BAD_REQUEST, ERR_TENANT_DISABLED, ERR_INVALID_URL, ERR_SCHEME_NOT_ALLOWED,
            ERR_USERINFO_NOT_ALLOWED, ERR_INVALID_HOST, ERR_HOST_NOT_PUBLIC, ERR_PORT_NOT_ALLOWED,
            ERR_DOMAIN_NOT_ALLOWED, ERR_BLOCKED_PRIVATE_ADDRESS, ERR_DNS_FAILED, ERR_ROBOTS_DISALLOWED,
            ERR_TOO_MANY_REDIRECTS, ERR_HTTP_STATUS, ERR_AUTH_REQUIRED, ERR_DOWNLOAD_BLOCKED,
            ERR_UNSUPPORTED_CONTENT_TYPE, ERR_RESPONSE_TOO_LARGE, ERR_TIMEOUT, ERR_NETWORK_ERROR,
            ERR_CAPTURE_FAILED, ERR_BROWSER_UNAVAILABLE, ERR_SCRIPT_MISSING, ERR_CANCELLED, ERR_BUSY,
            ERR_RUN_NOT_FOUND, ERR_SIR_INVALID, ERR_VALIDATION_FAILED, ERR_UNSAFE_OUTPUT, ERR_RENDER_FAILED,
            ERR_INTERNAL);

    /** 外部图片/图标策略：默认占位，不热链外网。 */
    public static final String EXTERNAL_ASSET_PLACEHOLDER = "placeholder-no-hotlink";

    /** 复刻模式：DOM_ONLY（无 VLM，如实标注降级） / DOM_PLUS_VLM。 */
    public static final String MODE_DOM_ONLY = "DOM_ONLY";
    public static final String MODE_DOM_PLUS_VLM = "DOM_PLUS_VLM";

    /** 交互元素占位事件标记（SIR child.props 与审计中记录；不输出脚本/代码）。 */
    public static final String INTERACTIVE_PLACEHOLDER_EVENT = "placeholderEvent";
}
