package org.flowengine.common.satoken.ticket;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.redis.utils.RedisUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * 长连接票据（WebSocket / SSE 握手用）
 *
 * <p>握手请求无法像普通接口那样带自定义请求头，历史上前端只能把 access token 拼在
 * URL 上（{@code ?Authorization=Bearer xxx}）。URL 会写进浏览历史、Referer、
 * 网关与代理访问日志，等于把长期凭据公开出去。票据就是为这个场景准备的替身：
 * 前端先用带 Authorization 头的普通接口换一张票，再把票放进握手 URL。</p>
 *
 * <p>票据本身不是令牌，只是 Redis 里一条指向当前访问令牌的短时效记录：
 * <ul>
 *   <li>有效期默认 60 秒 —— 足够完成一次握手，泄漏后的可利用窗口也极小；</li>
 *   <li>由已登录会话签发 —— 未登录拿不到票，票也不能兑换出超出原会话的权限；</li>
 *   <li>不删除、只过期 —— SSE / WebSocket 客户端断线重连时会复用同一个 URL，
 *       做成一次性会让所有自动重连都失败，故以短 TTL 代替一次性语义。</li>
 * </ul>
 * 票据值本身不出现在任何响应体以外的位置，服务端换回的 access token 仅留在线程内，
 * 不会回传给客户端。</p>
 */
@Slf4j
@Service
public class ConnectionTicketService {

    /** 握手 URL 上承载票据的参数名，前端与后端必须一致 */
    public static final String PARAM = "ticket";

    /** 票据明文长度上限，超出直接判非法，避免把超长字符串喂给 Redis */
    private static final int MAX_TICKET_LENGTH = 64;

    private static final String KEY_PREFIX = "auth:conn-ticket:";

    /**
     * 票据有效期（秒）。
     * 60 秒是权衡值：握手在签出后毫秒级完成，留出的余量仅供断线重连复用同一 URL。
     */
    @Value("${flowengine.auth.connection-ticket-timeout:60}")
    private long timeout;

    public long getTimeout() {
        return timeout;
    }

    /**
     * 为当前会话签发票据
     *
     * @param tokenValue 当前 access token；为空说明会话无效，不予签发
     * @return 票据明文；会话无效时返回 null
     */
    public String issue(String tokenValue) {
        if (tokenValue == null || tokenValue.isBlank()) {
            return null;
        }
        String ticket = UUID.randomUUID().toString().replace("-", "");
        RedisUtils.setCacheObject(KEY_PREFIX + ticket, tokenValue, timeout, TimeUnit.SECONDS);
        return ticket;
    }

    /**
     * 用票据换回 access token
     *
     * <p>调用方拿到令牌后自行决定怎么用：WebSocket 拦截器用它解析 LoginUser，
     * IM 握手把它放进会话属性供后续上行消息绑定登录态。令牌不会离开服务端。</p>
     *
     * @param ticket 握手 URL 上的票据
     * @return 绑定的 access token；票据缺失、超长、过期时返回 null
     */
    public String resolve(String ticket) {
        if (ticket == null || ticket.isBlank() || ticket.length() > MAX_TICKET_LENGTH) {
            return null;
        }
        String tokenValue = RedisUtils.getCacheObject(KEY_PREFIX + ticket);
        if (tokenValue == null || tokenValue.isBlank()) {
            log.debug("[连接票据] 票据无效或已过期");
            return null;
        }
        return tokenValue;
    }

    /**
     * 主动作废票据（登出、踢下线时调用，防止已下线的会话继续握手）
     */
    public void revoke(String ticket) {
        if (ticket == null || ticket.isBlank() || ticket.length() > MAX_TICKET_LENGTH) {
            return;
        }
        RedisUtils.deleteObject(KEY_PREFIX + ticket);
    }
}
