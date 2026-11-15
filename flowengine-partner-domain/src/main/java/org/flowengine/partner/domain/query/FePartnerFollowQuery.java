package org.flowengine.partner.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 伙伴跟进记录列表查询条件（契约 01 卷资源 follow，owner 档）。
 * 20261115-chenweihua：scope=mine|dept|all 经父伙伴归属收敛（子资源表无归属列）。
 */
@Data
@Accessors(chain = true)
public class FePartnerFollowQuery {

    /** 所属伙伴 id（可选过滤） */
    private Long partnerId;

    /** 关键字：跟进内容 / 跟进人姓名 模糊 */
    private String keyword;

    /** 跟进方式过滤：phone / visit / online / meeting / other */
    private String followType;

    /** 数据范围：mine / dept / all（owner 档）；不传按 mine */
    private String scope;

    /** 排序字段（白名单：createTime/followerName），非法回退默认序 */
    private String sort;

    /** 排序方向：asc / desc，缺省按 asc */
    private String orderDirection;
}