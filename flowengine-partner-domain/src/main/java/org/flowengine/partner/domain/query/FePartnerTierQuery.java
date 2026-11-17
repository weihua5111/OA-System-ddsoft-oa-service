package org.flowengine.partner.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 伙伴 Kraljic 分层列表查询条件（契约 01 卷资源 partnerTier，owner 档）。
 * 20261116-chenweihua：scope=mine|dept|all 经父伙伴归属收敛（子资源表无归属列）。
 */
@Data
@Accessors(chain = true)
public class FePartnerTierQuery {

    /** 所属伙伴 id（可选过滤） */
    private Long partnerId;

    /** 关键字：分层名称 / 分层编码 / 负责人 模糊 */
    private String keyword;

    /** 角色维度过滤：partner_role_type 枚举 */
    private String roleType;

    /** Kraljic 象限过滤：strategic / leverage / bottleneck / routine */
    private String quadrant;

    /** 数据范围：mine / dept / all（owner 档）；不传按 mine */
    private String scope;

    /** 排序字段（白名单：spendAmount/riskLevel/updateTime），非法回退默认序 */
    private String sort;

    /** 排序方向：asc / desc，缺省按 asc */
    private String orderDirection;
}
