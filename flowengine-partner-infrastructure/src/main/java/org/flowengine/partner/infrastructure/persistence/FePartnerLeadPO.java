package org.flowengine.partner.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * fe_partner_lead 持久化对象（仅 infrastructure 可见，契约 00 §4）。
 * 20261116-chenweihua：converted_opp_id 转化回写；日期列 date。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_lead")
public class FePartnerLeadPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private String leadNo;
    private String company;
    private String contact;
    private String region;
    private String intentLine;
    private String source;
    private String status;
    private LocalDate createdAt;
    private Long convertedOppId;
    private String note;
    private Long ownerId;
    private String ownerName;
    private Long deptId;
    private String deptName;
    private String remark;
    private String delFlag;
    @Version
    private Integer version;
    private String tenantId;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
}