package org.flowengine.partner.domain.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import tools.jackson.databind.annotation.JsonSerialize;
import org.flowengine.partner.domain.common.PartnerNumberSerializer;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 伙伴邀请（契约 01 卷资源 invitation，表 fe_partner_invitation）。
 * 20261115-chenweihua：owner 档 —— 收敛依据是内部列 inviter_id（表无 partner_id/dept 列）。
 *
 * <p>纯 POJO；对外字段以附录 A.6 为准
 * （id/inviteNo/partnerName/roleType/inviteeContact/inviteePhone/token/expireTime/status/inviterName）。
 * inviter_id 是内部列，不进对外 DTO。
 *
 * <p>token / inviteNo 由后端生成（默认 7 天有效期）；status 是状态机：
 * 通用 PUT 不碰 status；DELETE 语义是「取消」（仅 pending 可取消，置 cancelled 而非逻辑删）。
 */
@Data
@Accessors(chain = true)
public class FePartnerInvitation implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 邀请单号（后端生成：INV + 雪花） */
    private String inviteNo;

    /** 拟邀请伙伴名称 */
    private String partnerName;

    /** partner_role_type 枚举：supplier/dealer/service/agent/isv/outsourcer/strategic */
    private String roleType;

    /** 被邀请人联系方式（联系人姓名或邮箱） */
    private String inviteeContact;

    /** 被邀请人手机号 */
    private String inviteePhone;

    /** 邀请令牌（后端生成；注册链接 /partner/register?token=xxx） */
    private String token;

    /** 过期时间 yyyy-MM-dd HH:mm:ss（缺省创建后 7 天） */
    private String expireTime;

    /** invitation_status 枚举：pending / accepted / expired / cancelled */
    private String status;

    /** 邀请人姓名（服务端取登录态 nickName） */
    private String inviterName;

    /** 乐观锁版本号：新建置 1，修改必带 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer version;

    /** 邀请人 userId（内部列，owner 档数据权限收敛依据） */
    @JsonIgnore
    private Long inviterId;

    @JsonIgnore
    private String delFlag;

    @JsonIgnore
    private String tenantId;

    @JsonIgnore
    private String createBy;

    @JsonIgnore
    private LocalDateTime createTime;

    @JsonIgnore
    private String updateBy;

    @JsonIgnore
    private LocalDateTime updateTime;
}