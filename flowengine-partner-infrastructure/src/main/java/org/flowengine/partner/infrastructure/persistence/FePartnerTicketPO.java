package org.flowengine.partner.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * fe_partner_ticket 持久化对象（仅 infrastructure 可见，契约 00 §4）。
 * 20261116-chenweihua：partner 为名称文本列（A.29）；与专项 SLA 工单 fe_partner_service_ticket 两套形状。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_ticket")
public class FePartnerTicketPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private String partner;
    private String type;
    private String title;
    private String priority;
    private String status;
    private String assignee;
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