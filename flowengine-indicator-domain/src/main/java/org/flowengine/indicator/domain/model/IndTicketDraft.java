package org.flowengine.indicator.domain.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 20261115-chenweihua
 * 工单新建提交体（契约 TicketDraft）。工单号/创建时间/状态/流转步骤由后端生成，
 * 前端不传 id（任务书 §4.2-9：工单号由后端发号）。
 */
@Data
@Schema(description = "工单新建提交体")
public class IndTicketDraft {

    private String type;

    private String indicatorId;

    private String indicatorName;

    private String unitId;

    private String unitName;

    private String title;

    private String initiator;

    /** 灯色：good/normal/watch/warn/none */
    private String level;
}