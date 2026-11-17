package org.flowengine.partner.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 经销授权列表查询条件（契约 03 卷 §3.2，专项族承接通用 CRUD，父伙伴 owner 档）。
 * 20261116-chenweihua：scope=mine|dept|all 经父伙伴归属收敛（授权表无归属列）。
 */
@Data
@Accessors(chain = true)
public class FePartnerAuthorizationQuery {

    /** 所属伙伴 id（可选过滤） */
    private Long partnerId;

    /** 关键字：授权编号模糊 */
    private String keyword;

    /** 授权等级精确：exclusive / regional / dealer */
    private String grade;

    /** 授权状态精确：active / suspended / terminated / expired */
    private String status;

    /** 数据范围：mine / dept / all（owner 档）；不传按 mine */
    private String scope;

    /** 排序字段（白名单：authNo/validFrom/validTo/creditLimit/createTime），非法回退默认序 */
    private String sort;

    /** 排序方向：asc / desc，缺省按 desc */
    private String orderDirection;
}