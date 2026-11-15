package org.flowengine.indicator.domain.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 20261115-chenweihua
 * 静默窗口（契约 AlertSilence）。
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "静默窗口")
public class IndAlertSilence {

    private String id;

    private String name;

    /** 生效范围 */
    private String scope;

    private String reason;

    private String from;

    private String to;

    private Boolean enabled;
}
