package org.flowengine.partner.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 伙伴资质证照列表查询条件（契约 01 卷资源 qualification，owner 档）。
 * 20261115-chenweihua：scope=mine|dept|all 经父伙伴归属收敛（子资源表无归属列）。
 */
@Data
@Accessors(chain = true)
public class FePartnerQualificationQuery {

    /** 所属伙伴 id（可选过滤） */
    private Long partnerId;

    /** 关键字：证照名称 / 证书编号 / 发证机构 模糊 */
    private String keyword;

    /** 资质状态过滤：valid / expiring / expired / revoked */
    private String status;

    /** 数据范围：mine / dept / all（owner 档）；不传按 mine */
    private String scope;

    /** 排序字段（白名单：qualName/expireDate/createTime），非法回退默认序 */
    private String sort;

    /** 排序方向：asc / desc，缺省按 asc */
    private String orderDirection;
}
