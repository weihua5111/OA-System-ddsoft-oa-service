package org.flowengine.partner.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * 20261116-chenweihua
 * 伙伴等级调整流水持久化对象（fe_partner_grade_log）。
 * 雪花主键 + @Version 全局乐观锁；零 XML、零裸 SQL。
 * create_time 即契约「调级时间 createTime」；role_id 存 partner_role_type 代码（非外键）；
 * process_inst_id 是审批预留列（决策 D1）。
 * 只写不改：仓储实现不提供 update/delete（@Version 仅为公共列形状保留）。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_grade_log")
public class FePartnerGradeLogPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long partnerId;

    /** 角色标识：partner_role_type 代码（roles 落 JSON 无独立角色表，非外键） */
    private String roleId;

    private String oldGrade;

    private String newGrade;

    private String reason;

    /** 审批流程实例 id 预留（决策 D1：只预留不实现） */
    private String processInstId;

    private String remark;

    private String delFlag;

    private String tenantId;

    @Version
    private Integer version;

    private String createBy;

    /** 契约 createTime（调级时间）映射此列 */
    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;
}
