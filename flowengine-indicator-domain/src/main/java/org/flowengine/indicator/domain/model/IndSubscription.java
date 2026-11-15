package org.flowengine.indicator.domain.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 20261115-chenweihua
 * 订阅（契约 Subscription）。channels/receivers 是字符串数组；
 * 订阅归属当前登录用户，不跨用户可见。
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "订阅")
public class IndSubscription {

    private String id;

    private String name;

    private String targetType;

    private String targetId;

    private String targetName;

    /** 触发条件（人话描述） */
    private String condition;

    /** 推送频率 */
    private String frequency;

    private List<String> channels;

    private List<String> receivers;

    private Boolean enabled;

    private String lastSentAt;

    private String nextAt;
}
