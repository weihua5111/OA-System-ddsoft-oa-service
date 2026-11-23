package org.flowengine.common.monitor.slow;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;

/**
 * 浏览器侧超时上报载荷。
 *
 * <p>前端只提交它自己看得到的事实（方法、路径、等待时长、Resource Timing 分段、页面位置），
 * 用户身份与来源 IP 由后端从会话和请求中补齐，避免客户端自报身份。
 */
@Data
@Accessors(chain = true)
public class ClientTimeoutReport implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 与原始请求 X-Trace-Id 同源，用于关联后端应用日志和慢请求记录 */
    private String traceId;

    private String uri;

    private String httpMethod;

    /** 事件类型：TIMEOUT / BACKEND_DOWN / BACKEND_RECOVERED / BACKEND_STILL_DOWN */
    private String eventType;

    /** 探活结论、恢复说明等补充证据 */
    private String detail;

    /** 等待/探活累计时长（ms） */
    private Integer waitedMs;

    /** 该请求配置的超时值（ms） */
    private Integer timeoutMs;

    /** 前端实测等待时长（ms） */
    private Integer elapsedMs;

    /** axios 错误码，例如 ECONNABORTED */
    private String errorCode;

    /** axios 原始 message，不含响应体 */
    private String message;

    private String pagePath;

    private String pageTitle;

    /** Resource Timing 拆分：排队 / 等待 / 下载 */
    private String breakdown;

    private String device;

    private String viewport;

    /** 浏览器发生时刻（ISO 8601） */
    private String clientTime;

    /** 本地暂存后补报时的原始发生时刻 */
    private String reportedAt;
}
