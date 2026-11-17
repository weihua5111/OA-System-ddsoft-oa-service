package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 线索转化入参（契约 05 卷 §5.2 POST /partner/opportunity/lead/convert）。
 *
 * <p>20261116-chenweihua：仅 new/following 线索可转化，承接伙伴必须 qualified；
 * 新商机 title={company} {intentLine}商机、stage=qualified，来源市场活动/官网注册映射为自拓；
 * 转化成功回写线索 converted + convertedOppId，返回新商机 id。</p>
 */
@Data
public class PartnerLeadConvertCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 线索 id（必填） */
    private Long id;
    /** 承接伙伴主档 id（必选，必须 qualified） */
    private Long partnerId;
    /** 预计金额（万元，必须大于 0） */
    private BigDecimal expectedAmount;
    /** 预计关闭日期 yyyy-MM-dd（必须晚于今天） */
    private String expectedCloseAt;
}