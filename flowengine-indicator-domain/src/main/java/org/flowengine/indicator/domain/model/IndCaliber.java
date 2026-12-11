package org.flowengine.indicator.domain.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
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

    // ==================== 领域规则 ====================
    // 原先散在 IndicatorWriteService.saveCaliber 的 mergeCaliber 与新增分支里，规则跟着数据走。

    /**
     * 同名口径更新：只覆盖补丁非 null 字段（payload 布尔装箱，null＝保持原值，
     * 显式 false 也要覆盖，不能与「未传」混淆）。
     */
    public void mergeFrom(IndCaliberPayload payload) {
        if (payload.getDefaultFlag() != null) {
            this.defaultFlag = payload.getDefaultFlag();
        }
        if (payload.getEnabled() != null) {
            this.enabled = payload.getEnabled();
        }
        if (payload.getIngested() != null) {
            this.ingested = payload.getIngested();
        }
        if (payload.getNote() != null) {
            this.note = payload.getNote();
        }
        if (payload.getVersion() != null) {
            this.version = payload.getVersion();
        }
        if (payload.getEffectiveFrom() != null) {
            this.effectiveFrom = payload.getEffectiveFrom();
        }
        if (payload.getEffectiveTo() != null) {
            this.effectiveTo = payload.getEffectiveTo();
        }
        if (payload.getOwner() != null) {
            this.owner = payload.getOwner();
        }
        if (payload.getAdditive() != null) {
            this.additive = payload.getAdditive();
        }
    }

    /**
     * 新增口径缺省：强制 isDefault=false/enabled=true/ingested=false（演示层 spread 顺序），
     * note 未填落空串，其余字段照抄补丁。
     */
    public void initAsNew(IndCaliberPayload payload) {
        this.name = payload.getName();
        this.defaultFlag = false;
        this.enabled = true;
        this.ingested = false;
        this.note = payload.getNote() != null ? payload.getNote() : "";
        this.version = payload.getVersion();
        this.effectiveFrom = payload.getEffectiveFrom();
        this.effectiveTo = payload.getEffectiveTo();
        this.owner = payload.getOwner();
        this.additive = payload.getAdditive();
    }
}