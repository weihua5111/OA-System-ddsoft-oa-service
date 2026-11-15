package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 三单匹配入参（契约 02 卷 §2.4 POST /partner/settlement/invoice/match）。
 *
 * @author flowengine
 */
@Data
public class PartnerInvoiceMatchCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 发票 id（必带） */
    private Long invoiceId;
}