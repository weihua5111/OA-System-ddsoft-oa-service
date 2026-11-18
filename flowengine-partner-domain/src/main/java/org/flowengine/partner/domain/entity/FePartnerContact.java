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
 * 伙伴联系人（契约 01 卷资源 contact，表 fe_partner_contact）。
 * 20261115-chenweihua：owner 档子资源 —— 本表无 owner_id/dept_id 列，归属借父伙伴 fe_partner 推导。
 *
 * <p>isPrimary 每伙伴至多一个（部分唯一索引兜底，服务端收敛：置主时清掉同伙伴其它主联系人）。
 *
 * <p>纯 POJO；对外字段以附录 A.2 为准（id/partnerId/name/title/decisionRole/phone/email/isPrimary），
 * remark 与审计列不进对外 DTO。
 */
@Data
@Accessors(chain = true)
public class FePartnerContact implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 所属伙伴 fe_partner.id，字符串出参 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;

    private String name;

    /** 职务 */
    private String title;

    /** partner_decision_role 枚举：decision / user / finance */
    private String decisionRole;

    private String phone;

    private String email;

    /** 是否主联系人（每伙伴至多一个） */
    private Boolean isPrimary;

    /** 乐观锁版本号：新建置 1，修改必带 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer version;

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