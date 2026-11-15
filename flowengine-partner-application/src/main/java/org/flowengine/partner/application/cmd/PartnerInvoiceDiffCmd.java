package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 发票差异处理入参（契约 02 卷 §2.4 POST /partner/settlement/invoice/diff）。
 *
 * <p>action=supplement（补票挂账并挂起付款）/ return（退票作废）/ post（差异挂账允许付款）。
 * 处理说明兼容契约 note 与 demo remark 两种命名（note 优先）。</p>
 *
 * @author flowengine
 */
@Data
public class PartnerInvoiceDiffCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 发票 id（必带） */
    private Long invoiceId;
    /** 处理人（必填，留痕） */
    private String handler;
    /** supplement/return/post */
    private String action;
    /** 处理说明（契约命名，优先） */
    private String note;
    /** 处理说明（demo 命名） */
    private String remark;
}