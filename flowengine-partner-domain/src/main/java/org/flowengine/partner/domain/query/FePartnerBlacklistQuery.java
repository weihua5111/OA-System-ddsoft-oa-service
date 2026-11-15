package org.flowengine.partner.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 伙伴黑名单/灰名单列表查询条件（契约 01 卷资源 blacklist，owner 档）。
 * 20261115-chenweihua：scope=mine|dept|all 经父伙伴归属收敛（子资源表无归属列）。
 * 注意：本 Query 的 scope 是数据范围口径；实体上的 scope 字段是「生效范围 group/company」，两者不同。
 */
@Data
@Accessors(chain = true)
public class FePartnerBlacklistQuery {

    /** 所属伙伴 id（可选过滤） */
    private Long partnerId;

    /** 关键字：伙伴名称 / 列入原因 模糊 */
    private String keyword;

    /** 类型过滤：black / gray */
    private String type;

    /** 状态过滤：active / released */
    private String status;

    /** 数据范围：mine / dept / all（owner 档）；不传按 mine */
    private String scope;

    /** 排序字段（白名单：effectiveDate/createTime/partnerName），非法回退默认序 */
    private String sort;

    /** 排序方向：asc / desc，缺省按 asc */
    private String orderDirection;
}