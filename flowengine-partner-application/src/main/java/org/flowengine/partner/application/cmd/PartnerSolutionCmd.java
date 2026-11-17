package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 联合方案创建入参（契约 05 卷 §5.2 POST /partner/opportunity/solution）。
 *
 * <p>20261116-chenweihua：create 直接 reviewing；分成合计必须为 1、伙伴分成不超 50%、
 * 金额必须大于 0（demo checkSolution 单一口径）；partnerId 取自所属商机，不接受客户端入参。</p>
 */
@Data
public class PartnerSolutionCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 所属商机 id（必选，必须进行中） */
    private Long oppId;
    /** 方案名称（必填） */
    private String title;
    /** 我方分成（0–1） */
    private BigDecimal ourShare;
    /** 伙伴分成（0–1，不得超过 0.5） */
    private BigDecimal partnerShare;
    /** 方案金额（万元，必须大于 0） */
    private BigDecimal amount;
    /** 提交人（必填，复核人不得与之相同） */
    private String submittedBy;
    private String remark;
}