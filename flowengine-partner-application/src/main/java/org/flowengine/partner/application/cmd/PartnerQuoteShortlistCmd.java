package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 报价入围/淘汰入参（契约 02 卷 §2.3，demo setQuoteShortlist）。
 * shortlisted=true → shortlisted，false → rejected。
 */
@Data
public class PartnerQuoteShortlistCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long quoteId;
    /** true 入围 / false 淘汰 */
    private Boolean shortlisted;
}