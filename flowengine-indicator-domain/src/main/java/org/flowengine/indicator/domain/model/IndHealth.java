package org.flowengine.indicator.domain.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 20261115-chenweihua
 * 健康检查（契约 HealthInfo）。前端 DS.testConnection 据此判断接口态是否可连。
 */
@Data
@Schema(description = "健康检查")
public class IndHealth {

    private boolean ok;

    private String service;

    private String time;
}