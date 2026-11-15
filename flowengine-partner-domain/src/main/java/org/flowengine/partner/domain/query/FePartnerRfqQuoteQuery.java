package org.flowengine.partner.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 询价报价列表查询条件（契约 02 卷 §2.3，owner 档）。
 * 比价矩阵按 rfqId 拉某询价单的全部报价。
 */
@Data
@Accessors(chain = true)
public class FePartnerRfqQuoteQuery {

    private String scope;
    private Long ownerId;
    private Long deptId;

    /** 所属询价单（比价矩阵必传） */
    private Long rfqId;
    /** 报价供应商 */
    private Long partnerId;
    /** 状态精确 */
    private String status;

    private String sort;
    private String orderDirection;
}