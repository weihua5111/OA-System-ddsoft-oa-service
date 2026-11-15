package org.flowengine.indicator.domain.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 20261115-chenweihua
 * 工单（契约 Ticket）。flow 是四步流转；awaitConfirm 决定前端「确认/退回」按钮是否出现。
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "工单")
public class IndTicket {

    private String id;

    private String type;

    private String indicatorId;

    private String indicatorName;

    private String unitId;

    private String unitName;

    private String title;

    private String initiator;

    private String createdAt;

    private String status;

    /** 灯色：good/normal/watch/warn/none */
    private String level;

    private List<IndTicketFlow> flow;

    private String feedback;

    /** 责任人已反馈、等待运监确认 */
    private Boolean awaitConfirm;
}
