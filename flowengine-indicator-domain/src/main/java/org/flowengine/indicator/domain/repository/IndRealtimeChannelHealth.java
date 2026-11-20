package org.flowengine.indicator.domain.repository;

/**
 * 20261115-chenweihua
 * 实时通道健康探活端口（任务书 §7.5：/api/health 须返回数据库/缓存/实时通道健康状态）。
 * 为什么是端口：SSE 广播枢纽在 api 层，应用层健康检查不得反向 import api（分层规范 §5.4），
 * 故 domain 定义探活契约、api 层枢纽实现，应用层只注入本端口。
 */
public interface IndRealtimeChannelHealth {

    /** 通道是否存活（广播调度器未停机即视为存活；连接数为 0 不代表故障） */
    boolean isHealthy();

    /** 当前在线 SSE 连接数（信息量，供运维观测，不参与健康判定） */
    int activeConnections();
}