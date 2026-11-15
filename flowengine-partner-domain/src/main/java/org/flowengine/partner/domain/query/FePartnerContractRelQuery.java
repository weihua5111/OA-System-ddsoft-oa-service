package org.flowengine.partner.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 伙伴合同/客户关联列表查询条件（契约 01 卷资源 contractRel，owner 档）。
 * 20261115-chenweihua：scope=mine|dept|all 经父伙伴归属收敛（子资源表无归属列）。
 */
@Data
@Accessors(chain = true)
public class FePartnerContractRelQuery {

    /** 所属伙伴 id（可选过滤） */
    private Long partnerId;

    /** 关键字：合同编号 / 合同名称 模糊 */
    private String keyword;

    /** 关联类型过滤：contract / customer */
    private String contractType;

    /** 合同状态过滤（中文）：履行中 / 已到期 / 待签署 */
    private String status;

    /** 数据范围：mine / dept / all（owner 档）；不传按 mine */
    private String scope;

    /** 排序字段（白名单：contractNo/signDate/expireDate/createTime），非法回退默认序 */
    private String sort;

    /** 排序方向：asc / desc，缺省按 asc */
    private String orderDirection;
}
