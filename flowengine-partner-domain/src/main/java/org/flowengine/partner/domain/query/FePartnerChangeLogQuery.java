package org.flowengine.partner.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 伙伴变更流水列表查询条件（契约 01 卷资源 changelog，owner 档）。
 * 20261115-chenweihua：scope=mine|dept|all 经父伙伴归属收敛（子资源表无归属列）。
 */
@Data
@Accessors(chain = true)
public class FePartnerChangeLogQuery {

    /** 所属伙伴 id（可选过滤） */
    private Long partnerId;

    /** 关键字：变更字段名 / 操作人 模糊 */
    private String keyword;

    /** 变更类型过滤：status / merge / sensitive / field 等 */
    private String changeType;

    /** 数据范围：mine / dept / all（owner 档）；不传按 mine */
    private String scope;

    /** 排序字段（白名单：createTime），非法回退默认序 */
    private String sort;

    /** 排序方向：asc / desc，缺省按 asc */
    private String orderDirection;
}