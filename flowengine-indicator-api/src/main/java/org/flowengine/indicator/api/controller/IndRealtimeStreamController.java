package org.flowengine.indicator.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.indicator.api.support.IndSseHub;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * 20261115-chenweihua
 * SSE 实时通道入口（B5，任务书 §4.3）。
 * 鉴权走 Bearer 头（前端 fetch＋ReadableStream，EventSource 带不了 Authorization）；
 * 权限码与轮询兜底端点 /api/realtime/values 同一份，B6 菜单种子无需新增。
 * data 行直接发 RealtimeItem[]（TS 契约优先，理由见 IndSseHub 类注）。
 */
@RestController("indicatorRealtimeStreamController")
@RequestMapping("/api/realtime")
@RequiredArgsConstructor
@Tag(name = "指标监测-实时推送", description = "SSE 实时推送通道：实时值订阅与按租户广播")
public class IndRealtimeStreamController {

    private final IndSseHub sseHub;

    /** 实时推送订阅；key 当前仅支持 realtime（前端 DS.stream('realtime')） */
    @SaCheckPermission("indicator:realtime:list")
    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(summary = "SSE 实时推送订阅（key 仅支持 realtime）")
    public SseEmitter stream(@RequestParam("key") String key, HttpServletResponse response) {
        if (!"realtime".equals(key)) {
            throw new ServiceException("不支持的实时订阅键：" + key, 400);
        }
        // 20261115-chenweihua 必须显式覆写 Content-Type：全局 SaInterceptor 的鉴权 lambda
        // （SecurityConfig#addInterceptors）在控制器执行前对每个受检请求预设 application/json，
        // 而 SseEmitter.extendResponse 只在 Content-Type 为 null 时才补 text/event-stream，
        // 不覆写就会以 application/json 发 SSE 流。produces 属性只参与路由匹配，不会写响应头。
        // 不改共享 SecurityConfig（范围外）；仓库既有 SSE 端点靠 @SaIgnore 或路径排除绕开预设，
        // 本端点要保留 @SaCheckPermission 注解鉴权，故在鉴权通过后的成功路径上自行覆写。
        response.setContentType(MediaType.TEXT_EVENT_STREAM_VALUE);
        // 请求线程有登录态，此时捕获租户；调度线程无 SaToken 上下文，广播按此租户 dynamic 取数
        return sseHub.subscribe(TenantHelper.getTenantIdOrDefault());
    }
}