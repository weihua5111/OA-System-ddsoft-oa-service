package org.flowengine.common.monitor.slow;

import lombok.Data;
import lombok.experimental.Accessors;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 页面级耗时记录（20261118-chenweihua）。
 *
 * <p><b>为什么要有这张表</b>：慢接口监控只看"单条请求 ≥1000ms"，而用户感知慢的典型形态是
 * "页面 3 秒、但每一条接口都只有 200~400ms"——10 条请求串起来就超阈值，单条永远不落库。
 * 本表按<b>一次页面访问</b>为单位落一条，判定口径是页面总时长，不是单接口。
 *
 * <p>三段拆分解释"慢在哪"：
 * <ul>
 *   <li>{@code queueMs}：浏览器排队（同域 6 连接被长轮询/SSE 占用时的等待，服务端完全看不到）；</li>
 *   <li>{@code ttfbMs}：从发出到首字节（含代理、网络、服务端处理）；</li>
 *   <li>{@code downloadMs}：首字节到收完（大响应体，如菜单 900KB）。</li>
 * </ul>
 * 三段之和≈各接口耗时之和；与 {@code totalMs}（页面墙上时间）的差值就是前端渲染/解析/空闲。
 */
@Data
@Accessors(chain = true)
public class PageMetricRecord implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 页面路径（路由 path，如 /system/user） */
    private String pagePath;

    /** 页面标题 */
    private String pageTitle;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long userId;

    private String username;

    private String clientIp;

    /** 页面墙上时间：从路由切换到"网络静默"的耗时 */
    private long totalMs;

    /** 本次页面访问统计到的接口请求数 */
    private int requestCount;

    /** 浏览器排队合计（ms） */
    private long queueMs;

    /** 等待首字节合计（ms） */
    private long ttfbMs;

    /** 下载响应合计（ms） */
    private long downloadMs;

    /** 最慢的那条请求 */
    private String slowestUri;

    private long slowestMs;

    /** 最慢请求的三段拆分，如 "排队 320ms / 等待 150ms / 下载 40ms" */
    private String slowestBreakdown;

    /** 接口明细原始文本，行格式：耗时ms\t排队\t等待\t下载\tURI（按耗时倒序，最多 15 行） */
    private String requestDetail;

    /** 设备类型：desktop / mobile / tablet */
    private String device;

    /** 视口尺寸，如 1920x1080 */
    private String viewport;

    private LocalDateTime createTime;
}
