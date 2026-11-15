package org.flowengine.partner.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 伙伴邀请列表查询条件（契约 01 卷资源 invitation，owner 档）。
 * 20261115-chenweihua：收敛依据是 inviter_id（表无 partner_id/dept 列）：
 * 超管 scope=all 不收敛；其余情形（含非超管的 dept/all）一律收敛到当前 userId。
 */
@Data
@Accessors(chain = true)
public class FePartnerInvitationQuery {

    /** 关键字：伙伴名称 / 联系人 / 手机号 / 邀请单号 模糊 */
    private String keyword;

    /** 状态过滤：pending / accepted / expired / cancelled */
    private String status;

    /** 角色过滤：partner_role_type 枚举（可选） */
    private String roleType;

    /** 数据范围：mine / dept / all（owner 档）；不传按 mine */
    private String scope;

    /** 排序字段（白名单：expireTime/createTime/partnerName/inviteNo），非法回退默认序 */
    private String sort;

    /** 排序方向：asc / desc，缺省按 asc */
    private String orderDirection;
}