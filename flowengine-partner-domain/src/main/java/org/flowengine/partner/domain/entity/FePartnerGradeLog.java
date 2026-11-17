package org.flowengine.partner.domain.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 伙伴等级调整流水（契约 01 卷 §1.2 role/grade 副作用，表 fe_partner_grade_log）。
 * 20261116-chenweihua：owner 档子资源 —— 归属借父伙伴 fe_partner 推导。
 *
 * <p><b>只写不改</b>（契约 01 卷 §1.6）：任何人不得 UPDATE/DELETE，
 * 因此 version 不对外暴露（无修改路径），仓储端口也不提供 update/delete。
 *
 * <p>对外字段：id/partnerId/roleId/oldGrade/newGrade/reason/createTime。
 * <b>roleId 存 partner_role_type 代码</b>（supplier/dealer/…）—— roles 落主档 JSON 无独立角色表，
 * 此列非外键（迁移 09 口径）。createTime 是业务字段「调级时间」，映射 create_time 列。
 * process_inst_id 是审批预留列（决策 D1：只预留不实现），不进对外 DTO。
 */
@Data
@Accessors(chain = true)
public class FePartnerGradeLog implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;

    /** 角色标识：partner_role_type 代码（roles 落 JSON 无独立角色表，非外键） */
    private String roleId;

    /** 调级前等级 A~E（首次评级为空） */
    private String oldGrade;

    /** 调级后等级 A~E */
    private String newGrade;

    /** 调级原因（必填） */
    private String reason;

    /** 调级时间（契约 createTime 字段映射 create_time 列），yyyy-MM-dd HH:mm:ss */
    private String createTime;

    /** 内部乐观锁列：只写不改，无对外修改路径，不暴露 */
    @JsonIgnore
    private Integer version;

    /** 审批流程实例 id 预留（决策 D1：只预留不实现），内部列不暴露 */
    @JsonIgnore
    private String processInstId;

    @JsonIgnore
    private String remark;

    @JsonIgnore
    private String delFlag;

    @JsonIgnore
    private String tenantId;

    @JsonIgnore
    private String createBy;

    @JsonIgnore
    private String updateBy;

    @JsonIgnore
    private LocalDateTime updateTime;
}
