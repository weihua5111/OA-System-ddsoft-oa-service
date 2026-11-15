package org.flowengine.partner.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 伙伴间关系列表查询条件（契约 01 卷资源 relation，owner 档）。
 * 20261115-chenweihua：scope=mine|dept|all 经父伙伴归属收敛（子资源表无归属列）。
 */
@Data
@Accessors(chain = true)
public class FePartnerRelationQuery {

    /** 所属伙伴 id（可选过滤） */
    private Long partnerId;

    /** 关键字：关联伙伴名称 / 关系描述 模糊 */
    private String keyword;

    /** 关系类型过滤：equity / parent_child / same_legal / other */
    private String relationType;

    /** 数据范围：mine / dept / all（owner 档）；不传按 mine */
    private String scope;

    /** 排序字段（白名单：relatedName/createTime），非法回退默认序 */
    private String sort;

    /** 排序方向：asc / desc，缺省按 asc */
    private String orderDirection;
}
