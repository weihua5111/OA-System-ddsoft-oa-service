package org.flowengine.indicator.domain.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 20261115-chenweihua
 * 指标口径（契约 IndicatorCaliber）。additive ∈ additive/semi/non-additive，
 * 注意前端契约的半可加是 semi 而非 semi-additive（任务书 §4.1-14 的写法与契约不一致，以契约为准）。
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "指标口径")
public class IndCaliber {

    private String name;

    /** 契约键是 isDefault。字段不能直接叫 isDefault：Lombok 会生成 getter isDefault()（隐式名 default）
        与 setter setDefault()，与字段隐式名 isDefault 分裂成两个属性，序列化同时输出 default＋isDefault 双键。
        改名 defaultFlag 后 getter isDefaultFlag()/setter setDefaultFlag() 与字段隐式名统一为 defaultFlag，
        再用 @JsonProperty 钉死成契约键 isDefault（序列化与反序列化两侧都生效）。 */
    @JsonProperty("isDefault")
    private boolean defaultFlag;

    private boolean enabled;

    private boolean ingested;

    private String note;

    private String version;

    private String effectiveFrom;

    private String effectiveTo;

    private String owner;

    private String additive;
}