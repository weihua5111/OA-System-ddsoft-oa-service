package org.flowengine.partner.application.dto;

import lombok.Data;
import lombok.experimental.Accessors;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 集中度分组明细项（契约 05 卷 §5.10 analytics/concentration，demo ConcentrationGroup.items 元素逐字）。
 * 20261116-chenweihua：share=该伙伴贡献额/角色总额（0–1）；level 按 share 判 normal/alert/critical（阈值 0.3/0.4）。
 */
@Data
@Accessors(chain = true)
public class PartnerConcentrationItemDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;

    private String partnerName;

    /** 贡献额（万元） */
    private BigDecimal amount;

    /** 角色内占比 0–1 */
    private BigDecimal share;

    /** 集中度等级：normal/alert/critical */
    private String level;
}