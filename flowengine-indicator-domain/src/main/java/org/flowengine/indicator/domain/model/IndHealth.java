package org.flowengine.indicator.domain.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.flowengine.indicator.domain.support.IndNumberSerializer;
import tools.jackson.databind.annotation.JsonSerialize;

/**
 * 20261115-chenweihua
 * 健康检查（契约 HealthInfo）。前端 DS.testConnection 据此判断接口态是否可连。
 * 20261115-chenweihua 追加依赖状态字段（任务书 §7.5 须覆盖数据库/缓存/实时通道）：
 * 纯增量，前端只读 ok/service/time 不受影响；任一依赖不可达时服务抛 503（ok=false 不得 200）。
 */
@Data
@Schema(description = "健康检查")
public class IndHealth {

    private boolean ok;

    private String service;

    private String time;

    /** 数据库探活状态（"ok"；不可达时整体 503，不会返回坏值） */
    @Schema(description = "数据库健康状态")
    private String db;

    /** 缓存探活状态（"ok"；Redis 读写往返验证） */
    @Schema(description = "缓存健康状态")
    private String cache;

    /** 实时通道在线 SSE 连接数（调度器存活即健康，连接数仅观测） */
    @Schema(description = "实时通道在线连接数")
    @JsonSerialize(using = IndNumberSerializer.class)
    private Integer realtimeConnections;
}