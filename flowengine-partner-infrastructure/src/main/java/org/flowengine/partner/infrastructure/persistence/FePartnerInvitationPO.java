package org.flowengine.partner.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * 20261115-chenweihua
 * 伙伴邀请持久化对象（fe_partner_invitation）。
 * 雪花主键 + @Version 全局乐观锁；零 XML、零裸 SQL。
 * expire_time 是 timestamp 列用 LocalDateTime；inviter_id 是 owner 档收敛内部列。
 * invite_no / token 部分唯一索引（del_flag=0）。remark 不映射。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_invitation")
public class FePartnerInvitationPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String inviteNo;

    private String partnerName;

    private String roleType;

    private String inviteeContact;

    private String inviteePhone;

    private String token;

    private LocalDateTime expireTime;

    private String status;

    private Long inviterId;

    private String inviterName;

    private String delFlag;

    private String tenantId;

    @Version
    private Integer version;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;
}