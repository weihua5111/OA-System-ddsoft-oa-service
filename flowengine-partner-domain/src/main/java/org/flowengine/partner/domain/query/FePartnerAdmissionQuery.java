package org.flowengine.partner.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 伙伴准入申请列表查询条件（契约 01 卷资源 admission，owner 档）。
 * 20261115-chenweihua：scope=mine|dept|all 经父伙伴归属收敛；
 * partnerId 为空的孤儿申请仅超管 all 可见（非超管列表按 partner_id IN 收敛自然排除）。
 */
@Data
@Accessors(chain = true)
public class FePartnerAdmissionQuery {

    /** 关联伙伴 id（可选过滤） */
    private Long partnerId;

    /** 关键字：伙伴名称 / 准入单号 模糊 */
    private String keyword;

    /** 状态过滤：draft / submitted / approved / rejected / cancelled */
    private String status;

    /** 申请角色过滤：partner_role_type 枚举 */
    private String roleType;

    /** 来源过滤：manual / import / invite / portal */
    private String source;

    /** 数据范围：mine / dept / all（owner 档）；不传按 mine */
    private String scope;

    /** 排序字段（白名单：submitDate/createTime/admissionNo），非法回退默认序 */
    private String sort;

    /** 排序方向：asc / desc，缺省按 asc */
    private String orderDirection;
}