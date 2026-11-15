package org.flowengine.indicator.domain.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 20261115-chenweihua
 * 抑制配置（契约 AlertInhibition）。
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "抑制配置")
public class IndAlertInhibition {

    private String id;

    private String name;

    /** 抑制源（上级单位） */
    private String source;

    /** 被抑制目标（下级单位） */
    private String target;

    /** 被抑制范围说明 */
    private String scope;

    /** 抑制原因说明 */
    private String reason;

    private Boolean enabled;
}
