package org.flowengine.partner.application.dto;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;

/**
 * 询价单通用桥接投影（契约附录 A.19，/partner/rfq 简化形）。
 *
 * <p>20261115-chenweihua：与专项完整形（FePartnerRfq）共用 fe_partner_rfq 表，
 * 通用资源页只取这些列：quotes=报价条数，awardedTo=中标供应商名（顿号连接）。
 * id 字符串雪花口径。
 */
@Data
@Accessors(chain = true)
public class PartnerRfqBriefDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String id;
    private String rfqNo;
    private String title;
    private String category;
    private String deadline;
    private String status;
    /** 报价条数 */
    private Integer quotes;
    /** 中标供应商名（顿号连接，未定标为空） */
    private String awardedTo;
}