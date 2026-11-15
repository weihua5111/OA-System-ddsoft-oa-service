package org.flowengine.indicator.domain.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 20261115-chenweihua
 * 口径保存补丁（契约 caliberSave 的 caliber：Partial&lt;IndicatorCaliber&gt; &amp; {name}）。
 * 不复用 IndCaliber 接收：其 isDefault/enabled/ingested 是 primitive boolean，
 * 反序列化缺省会落 false，无法区分「未传（保持原值）」与「显式改成 false」。
 * 全部布尔装箱，null 表示本次不改。isDefault 的双键陷阱同 IndCaliber（defaultFlag＋@JsonProperty）。
 */
@Data
@Schema(description = "口径保存补丁")
public class IndCaliberPayload {

    private String name;

    @JsonProperty("isDefault")
    private Boolean defaultFlag;

    private Boolean enabled;

    private Boolean ingested;

    private String note;

    private String version;

    private String effectiveFrom;

    private String effectiveTo;

    private String owner;

    private String additive;
}