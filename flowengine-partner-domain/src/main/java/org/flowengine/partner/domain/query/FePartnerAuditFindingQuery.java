package org.flowengine.partner.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 审核发现项列表查询条件（契约 05 卷 §5.7 audit 族读面补充 / 附录 A.100.16）。
 * 20261116-chenweihua：按所属审核 / 伙伴 / 状态 / 严重度过滤。
 */
@Data
@Accessors(chain = true)
public class FePartnerAuditFindingQuery {

    /** 所属审核计划 id 精确 */
    private Long auditId;

    /** 伙伴主档 id 精确 */
    private Long partnerId;

    /** 状态精确：open/rectifying/verified/closed */
    private String status;

    /** 严重度精确：major/minor/observation */
    private String severity;

    /** 排序字段（白名单：findingNo/openedAt/dueDate/status/severity/createTime），非法回退默认序 */
    private String sort;
    /** 排序方向 asc / desc */
    private String orderDirection;
}