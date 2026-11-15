package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 伙伴联系人新增/修改入参（契约 01 卷资源 contact，附录 A.2）。
 * 20261115-chenweihua：字段以附录 A 为准；version 修改必带。remark 不在对外形状，不收。
 * 修改时 partnerId 不可变更（联系人不允许跨伙伴迁移），服务层以存量记录的 partnerId 为准。
 */
@Data
public class PartnerContactCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    /** 所属伙伴 id（新建必带） */
    private Long partnerId;

    private String name;

    /** 职务 */
    private String title;

    /** partner_decision_role 枚举：decision / user / finance */
    private String decisionRole;

    private String phone;

    private String email;

    /** 是否主联系人（每伙伴至多一个，服务端收敛） */
    private Boolean isPrimary;

    /** 乐观锁版本号：修改必带 */
    private Integer version;
}