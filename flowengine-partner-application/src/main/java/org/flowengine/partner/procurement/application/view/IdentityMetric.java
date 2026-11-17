package org.flowengine.partner.procurement.application.view;

import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;

/**
 * 驾驶舱门户与身份指标（契约 06 卷 §6.7，附录 A IdentityMetric）。
 * 20261117-chenweihua：注册六项来自 identity 族注册申请；accounts=通过注册数、identities=FePartner 主档数；
 * openTodos/overdueTodos 来自派生待办（dueAt &lt; now）；conversion/rejectRate 4 位。
 *
 * @author chenweihua
 * @date 2026-11-17
 */
@Data
@Accessors(chain = true)
public class IdentityMetric {

    private Integer submitted = 0;
    private Integer approved = 0;
    private Integer rejected = 0;
    private Integer needsFix = 0;
    private BigDecimal conversion = BigDecimal.ZERO;
    private BigDecimal rejectRate = BigDecimal.ZERO;
    private Integer accounts = 0;
    private Integer identities = 0;
    private Integer openTodos = 0;
    private Integer overdueTodos = 0;
}