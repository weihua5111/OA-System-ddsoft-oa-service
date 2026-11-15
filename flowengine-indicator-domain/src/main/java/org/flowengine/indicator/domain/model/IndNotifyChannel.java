package org.flowengine.indicator.domain.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 20261115-chenweihua
 * 通知渠道（契约 NotifyChannel）。available=false 的渠道前端置灰并展示 desc；
 * 未接通渠道的判定来自后端配置，本实现按静态目录返回。
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "通知渠道")
public class IndNotifyChannel {

    private String key;

    private String name;

    /** 后端未接通时置灰 */
    private Boolean available;

    private String desc;
}
