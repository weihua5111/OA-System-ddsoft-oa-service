package org.flowengine.partner.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 伙伴敏感变更列表查询条件（契约 01 卷资源 sensitiveChange，owner 档）。
 * 20261116-chenweihua：scope=mine|dept|all 经父伙伴归属收敛（子资源表无归属列）。
 */
@Data
@Accessors(chain = true)
public class FePartnerSensitiveChangeQuery {

    /** 所属伙伴 id（可选过滤） */
    private Long partnerId;

    /** 关键字：申请人 / 审批人 / 变更原因 模糊 */
    private String keyword;

    /** 敏感字段类型过滤：bank_account / tax_no / payee_name */
    private String fieldType;

    /** 变更状态过滤：pending / approved / cooling / rejected / effective */
    private String status;

    /** 数据范围：mine / dept / all（owner 档）；不传按 mine */
    private String scope;

    /** 排序字段（白名单：submitTime/approveTime/createTime），非法回退默认序 */
    private String sort;

    /** 排序方向：asc / desc，缺省按 asc */
    private String orderDirection;
}
