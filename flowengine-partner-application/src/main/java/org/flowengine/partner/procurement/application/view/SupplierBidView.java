package org.flowengine.partner.procurement.application.view;

import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.partner.procurement.domain.model.TenderClarification;

import java.math.BigDecimal;
import java.util.List;

/**
 * 供应商本人投标投影（契约 06 卷 §6.6，附录 A SupplierBidView）。
 * 仅本人投标；含澄清往来；废标/拒收原因仅本人可见。
 *
 */
@Data
@Accessors(chain = true)
public class SupplierBidView {

    private String bidId;
    private String lotId;
    private String projectName;
    private String lotTitle;
    private String status;
    private Integer version = 0;
    private String techFile;
    private String bizFile;
    private String submittedAt;
    private BigDecimal quoteAmount = BigDecimal.ZERO;
    private List<TenderClarification> clarifications;
    private String rejectReason;
}