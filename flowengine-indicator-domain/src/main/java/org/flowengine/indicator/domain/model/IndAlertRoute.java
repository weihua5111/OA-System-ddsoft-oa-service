package org.flowengine.indicator.domain.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 20261115-chenweihua
 * 通知路由（契约 AlertRoute）。receivers 是字符串数组，不受全局 Number→String 影响。
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "通知路由")
public class IndAlertRoute {

    private String id;

    /** 灯色：good/normal/watch/warn/none */
    private String level;

    /** 适用范围 */
    private String scope;

    private List<String> receivers;

    private String channel;

    /** 超时未处置时长 */
    private String escalateAfter;

    /** 升级至 */
    private String escalation;

    private Boolean enabled;
}
