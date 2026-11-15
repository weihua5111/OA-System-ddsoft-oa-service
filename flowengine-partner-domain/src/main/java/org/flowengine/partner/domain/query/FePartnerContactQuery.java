package org.flowengine.partner.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 伙伴联系人列表查询条件（契约 01 卷资源 contact，owner 档）。
 * 20261115-chenweihua：scope=mine|dept|all 经父伙伴归属收敛（子资源表无归属列）。
 * partnerId 为可选过滤（详情页按伙伴拉联系人）；显式 partnerId 仍叠加范围收敛，防越权读取。
 */
@Data
@Accessors(chain = true)
public class FePartnerContactQuery {

    /** 所属伙伴 id（可选过滤） */
    private Long partnerId;

    /** 关键字：姓名 / 电话 / 邮箱 模糊 */
    private String keyword;

    /** 数据范围：mine / dept / all（owner 档）；不传按 mine */
    private String scope;

    /** 排序字段（白名单：name/createTime），非法回退默认序 */
    private String sort;

    /** 排序方向：asc / desc，缺省按 asc */
    private String orderDirection;
}