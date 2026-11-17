package org.flowengine.partner.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 专项商机列表查询条件（契约 05 卷 §5.2 opportunity 族 / 附录 A.100.9，owner 档）。
 * 20261116-chenweihua：scope=mine|dept|all 由应用服务经 PartnerDataScopeResolver 收敛到 ownerId/deptId。
 */
@Data
@Accessors(chain = true)
public class FePartnerOpportunityQuery {

    /** 数据范围：mine / dept / all（缺省 mine） */
    private String scope;
    /** 显式归属人过滤（优先于 scope，不叠加） */
    private Long ownerId;
    /** 显式部门过滤（优先于 scope，不叠加） */
    private Long deptId;

    /** 关键字：商机名称 / 商机编号 / 客户名称模糊（OR） */
    private String keyword;

    /** 阶段精确：lead / qualified / proposal / negotiation / won / lost */
    private String stage;

    /** 报备伙伴主档 id 精确 */
    private Long partnerId;

    /** 来源精确：伙伴报备 / 自拓 / 转介绍 / 市场活动 */
    private String source;

    /** 排序字段（白名单：oppNo/title/customerName/expectedAmount/stage/source/owner/createdAt/createTime），非法回退默认序 */
    private String sort;
    /** 排序方向 asc / desc */
    private String orderDirection;
}