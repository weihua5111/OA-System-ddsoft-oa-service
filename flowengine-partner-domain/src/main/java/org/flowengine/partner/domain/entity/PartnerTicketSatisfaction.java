package org.flowengine.partner.domain.entity;

import tools.jackson.databind.annotation.JsonSerialize;
import org.flowengine.partner.domain.common.PartnerNumberSerializer;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;

/**
 * 工单满意度回访（契约 05 卷 §5.4 / 附录 A.100.11 TicketSatisfaction，service.ts 同形状）。
 * 20261116-chenweihua：落 fe_partner_service_ticket.satisfaction text 列（JSON 对象），
 * 经 JsonTextSerializer 原样输出；score 1–5 整数，低分（≤3）comment 必填，at 精确到分钟。
 */
@Data
@Accessors(chain = true)
public class PartnerTicketSatisfaction implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 满意度评分 1–5 整数 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer score;

    /** 回访意见（低分必填原因，便于改进） */
    private String comment;

    /** 回访时刻 yyyy-MM-dd HH:mm */
    private String at;
}