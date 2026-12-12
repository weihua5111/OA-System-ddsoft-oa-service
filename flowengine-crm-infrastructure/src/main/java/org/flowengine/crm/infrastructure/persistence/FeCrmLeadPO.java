package org.flowengine.crm.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * CRM 销售线索持久化对象（fe_crm_lead）。
 * 规范 §1.1：表映射注解只允许出现在 infrastructure 侧 PO，领域实体保持纯 POJO。
 */
@Data
@Accessors(chain = true)
@TableName(value = "fe_crm_lead", autoResultMap = true)
public class FeCrmLeadPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String leadNo;

    private String leadName;

    private String customerName;

    private String source;

    private String status;

    private Integer level;

    private String contactName;

    private String contactPhone;

    private String contactEmail;

    /** 尊称 / 角色 / 部门职务 / 固定电话 / 传真 / 微信 / QQ */
    private String honorific;

    private String role;

    private String position;

    private String tel;

    private String fax;

    private String wechat;

    private String qq;

    private String industry;

    private String city;

    private Long ownerId;

    private String ownerName;

    private Long deptId;

    private String isPublic;

    private Long convertedCustomerId;

    private LocalDateTime convertTime;

    private Integer followupCount;

    private LocalDateTime lastFollowupTime;

    private LocalDateTime nextFollowupTime;

    private String remark;

    private String delFlag;

    private String tenantId;

    private Integer version;

    private Long createBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    private Long updateBy;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
    /** 1 置顶（BP-14：置顶的记录在列表里排最前） */
    private String isTop;

}
