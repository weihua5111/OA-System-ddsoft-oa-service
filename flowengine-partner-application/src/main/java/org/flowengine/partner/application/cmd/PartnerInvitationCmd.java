package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 伙伴邀请发送/修改入参（契约 01 卷资源 invitation，附录 A.6）。
 * 20261115-chenweihua：POST 即「发送邀请」动作（契约 §1.3）：
 * 邮箱/手机号格式校验、同联系人 pending 未过期查重；token/inviteNo/有效期由服务端生成。
 * status 由服务端维护（发送置 pending，取消走 DELETE 语义），不接受客户端入参；
 * inviterId/inviterName 服务端取登录态；version 修改必带。
 */
@Data
public class PartnerInvitationCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    /** 拟邀请伙伴名称（必填） */
    private String partnerName;

    /** partner_role_type 枚举（必填） */
    private String roleType;

    /** 被邀请人联系方式（联系人姓名或邮箱；与手机号至少填一项） */
    private String inviteeContact;

    /** 被邀请人手机号（与联系方式至少填一项） */
    private String inviteePhone;

    /** 过期时间（可选：yyyy-MM-dd 或 yyyy-MM-dd HH:mm:ss；缺省创建后 7 天） */
    private String expireTime;

    /** 乐观锁版本号：修改必带 */
    private Integer version;
}