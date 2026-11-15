package org.flowengine.indicator.domain.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.flowengine.indicator.domain.support.IndNumberSerializer;
import tools.jackson.databind.annotation.JsonSerialize;

/**
 * 20261115-chenweihua
 * 部门统计（契约 DeptStat）。落表 JSON 反序列化后回填，数值保持 number。
 *
 * <p>字段不能叫 qRed/qYellow：Lombok 生成 setQRed 后 Jackson 按 Introspector.decapitalize
 * 把隐式属性名保留为 "QRed"（前两字母大写不降级），与种子 JSON 的 "qRed" 对不上，
 * 反序列化静默丢值。改名 qualityRed/qualityYellow 再用 @JsonProperty 钉回契约键名
 * （与 IndCaliber.defaultFlag 同一修法）。
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "部门统计")
public class IndDeptStat {

    private String dept;

    @JsonSerialize(using = IndNumberSerializer.class)
    private Integer warn;

    @JsonSerialize(using = IndNumberSerializer.class)
    private Integer watch;

    @JsonSerialize(using = IndNumberSerializer.class)
    private Integer ingested;

    @JsonSerialize(using = IndNumberSerializer.class)
    private Integer monitored;

    /** 质量红灯数（契约键 qRed） */
    @JsonProperty("qRed")
    @JsonSerialize(using = IndNumberSerializer.class)
    private Integer qualityRed;

    /** 质量黄灯数（契约键 qYellow） */
    @JsonProperty("qYellow")
    @JsonSerialize(using = IndNumberSerializer.class)
    private Integer qualityYellow;
}