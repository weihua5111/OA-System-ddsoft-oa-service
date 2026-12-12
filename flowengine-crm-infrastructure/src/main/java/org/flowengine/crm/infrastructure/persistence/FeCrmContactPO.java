package org.flowengine.crm.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * CRM 联系人持久化对象（fe_crm_contact）。
 * 规范 §1.1：表映射注解只允许出现在 infrastructure 侧 PO，领域实体保持纯 POJO。
 */
@Data
@Accessors(chain = true)
@TableName(value = "fe_crm_contact", autoResultMap = true)
public class FeCrmContactPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String contactNo;

    private String contactName;

    private String gender;

    private LocalDate birthday;

    private String position;

    private String role;

    private LocalDateTime lastContactTime;

    private String phone;

    private String wechat;

    private String email;

    /** 固定电话 / 传真 / QQ / 所在地区 / 详细地址 / 下次跟进 */
    private String tel;

    private String fax;

    private String qq;

    private String region;

    private String address;

    private LocalDateTime nextFollowupTime;

    private Long customerId;

    private String customerName;

    private String isKey;

    private Long ownerId;

    private String ownerName;

    private Long deptId;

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
}
