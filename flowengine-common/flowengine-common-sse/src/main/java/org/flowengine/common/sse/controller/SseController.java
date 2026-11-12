package org.flowengine.common.sse.controller;

import cn.dev33.satoken.annotation.SaIgnore;
import cn.dev33.satoken.stp.StpUtil;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.ticket.ConnectionTicketService;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.redis.utils.RedisUtils;
import org.flowengine.common.sse.core.SseEmitterManager;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * SSE 控制器
 *
 * @author 陈伟华
 */
@Slf4j
@RestController
@ConditionalOnProperty(value = "sse.enabled", havingValue = "true")
@RequiredArgsConstructor
public class SseController implements DisposableBean {

    private final SseEmitterManager sseEmitterManager;

    private final ConnectionTicketService connectionTicketService;

    /**
     * 建立 SSE 连接
     *
     * <p>只认连接票据（{@code ?ticket=xxx}）：EventSource 无法携带自定义请求头，
     * 早期做法只能把 access token 拼在 URL 里，而 URL 会落到浏览历史、Referer
     * 与网关访问日志中，等于公开长期凭据。票据由前端用带 Authorization 头的
     * 普通接口换取，短时效失效。</p>
     *
     * <p>此前保留的「兼容旧客户端」分支（接受 {@code ?token=} 与
     * {@code ?Authorization=Bearer}）已拆除：前端改造完毕，条件不再成立，
     * 留着等于让凭据继续走URL，本次安全改造的目标就落空了。</p>
     */
    @GetMapping(value = "${sse.path}", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter connect(HttpServletRequest request) {
        String ticket = request.getParameter(ConnectionTicketService.PARAM);
        // 换回的access token 只在本方法内使用，不会回传给客户端
        String ticketToken = connectionTicketService.resolve(ticket, "sse");
        if (ticketToken == null) {
            log.warn("SSE连接被拒绝: 缺少有效连接票据");
            return createErrorEmitter("INVALID_TICKET");
        }

        Long userId = resolveUserIdByToken(ticketToken);
        if (userId == null) {
            log.warn("SSE连接被拒绝: 票据对应的会话已失效");
            return createErrorEmitter("INVALID_TICKET");
        }

        // 票据本身即连接的唯一标识，重连复用同一 URL 时也保持一一对应
        SseEmitter emitter = sseEmitterManager.connect(userId, ticket);
        if (emitter == null) {
            log.warn("SSE连接建立失败");
            return createErrorEmitter("CONNECT_FAILED");
        }
        return emitter;
    }

    /**
     * 通过 Token 从 Redis 获取 userId
     * 与 LoginHelper.login() 中存入 Redis 的 key 一致
     *
     * 20260511-陈伟华-新增：解决 Token 验证后无法获取用户信息的问题
     */
    private Long resolveUserIdByToken(String token) {
        try {
            Object user = RedisUtils.getCacheObject("satoken:session:" + token);
            if (user instanceof org.flowengine.common.core.domain.model.LoginUser loginUser) {
                return loginUser.getUserId();
            }
            return null;
        } catch (Exception e) {
            log.warn("从Redis获取LoginUser失败: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 创建错误 SSE Emitter
     * 返回错误信息后自动关闭连接，让前端 EventSource 触发 onerror 并自动重试
     *
     * 20260511-陈伟华-新增：解决 SSE 接口异常时 GlobalExceptionHandler 无法返回 JSON 的问题
     * 修复：不再抛出异常，避免触发 GlobalExceptionHandler
     */
    private SseEmitter createErrorEmitter(String errorCode) {
        SseEmitter emitter = new SseEmitter(3000L); // 3秒后自动关闭
        try {
            emitter.send(SseEmitter.event()
                .name("error")
                .data("{\"code\":\"" + errorCode + "\"}"));
        } catch (Exception e) {
            log.debug("SSE错误事件发送失败", e);
        } finally {
            emitter.complete();
        }
        // 不再抛出异常，静默完成连接
        return emitter;
    }

    /**
     * 关闭 SSE 连接
     */
    @SaIgnore
    @GetMapping(value = "${sse.path}/close")
    public R<Void> close() {
        try {
            String tokenValue = StpUtil.getTokenValue();
            Long userId = LoginHelper.getUserId();
            if (userId != null && tokenValue != null) {
                sseEmitterManager.disconnect(userId, tokenValue);
            }
        } catch (Exception ignored) {
        }
        return R.ok();
    }

    // 以下为demo仅供参考 禁止使用 请在业务逻辑中使用工具发送而不是用接口发送
//    /**
//     * 向特定用户发送消息
//     *
//     * @param userId 目标用户的 ID
//     * @param msg    要发送的消息内容
//     */
//    @GetMapping(value = "${sse.path}/send")
//    public R<Void> send(Long userId, String msg) {
//        SseMessageDto dto = new SseMessageDto();
//        dto.setUserIds(List.of(userId));
//        dto.setMessage(msg);
//        sseEmitterManager.publishMessage(dto);
//        return R.ok();
//    }
//
//    /**
//     * 向所有用户发送消息
//     *
//     * @param msg 要发送的消息内容
//     */
//    @GetMapping(value = "${sse.path}/sendAll")
//    public R<Void> send(String msg) {
//        sseEmitterManager.publishAll(msg);
//        return R.ok();
//    }

    /**
     * 清理资源。此方法目前不执行任何操作，但避免因未实现而导致错误
     */
    @Override
    public void destroy() throws Exception {
        // 销毁时不需要做什么 此方法避免无用操作报错
    }

}
