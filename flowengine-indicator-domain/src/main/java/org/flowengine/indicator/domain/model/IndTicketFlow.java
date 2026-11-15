package org.flowengine.indicator.domain.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 20261115-chenweihua
 * 工单流转步骤（契约 TicketFlow）。
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "工单流转步骤")
public class IndTicketFlow {

    private String step;

    private String actor;

    private String time;

    private Boolean done;
}
