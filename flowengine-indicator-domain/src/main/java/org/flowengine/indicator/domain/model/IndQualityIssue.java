package org.flowengine.indicator.domain.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.flowengine.indicator.domain.support.IndNumberSerializer;
import tools.jackson.databind.annotation.JsonSerialize;

/**
 * 20261115-chenweihua
 * 质量问题（契约 QualityIssue）。
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "质量问题")
public class IndQualityIssue {

    private String id;

    private String indicatorId;

    private String indicatorName;

    private String unitId;

    private String unitName;

    /** 四性：及时性/完整性/合理性/一致性 */
    private String nature;

    /** 灯色：green/yellow/red/gray */
    private String level;

    /** 问题描述（DB 列名 description，SQL 敏感词已换名） */
    private String desc;

    private String foundAt;

    @JsonSerialize(using = IndNumberSerializer.class)
    private Integer days;

    private String status;
}
