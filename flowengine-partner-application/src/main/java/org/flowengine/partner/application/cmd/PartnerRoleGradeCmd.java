package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 按角色调整等级入参（契约 01 卷 §1.3 POST /partner/info/role/grade）。
 * 20261116-chenweihua：grade 必须 A~E、reason 必填、伙伴必须拥有该 roleType 角色；
 * 副作用写 fe_partner_grade_log（只写不改，roleId 存角色代码）+ roles[].grade 同步 + 分级流水。
 */
@Data
public class PartnerRoleGradeCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long partnerId;

    /** 角色维度：partner_role_type 枚举 */
    private String roleType;

    /** 目标等级：A~E */
    private String grade;

    /** 调级原因（必填） */
    private String reason;
}