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
 * 工单快照（契约 05 卷 §5.1 桥接 ticket / 附录 A.29，真源 demo/business.ts Ticket）。
 * 20261116-chenweihua：owner 档；partner 为名称文本；
 * 与专项 SLA 工单 FePartnerServiceTicket 是两套形状，不复用。
 */
@Data
@Accessors(chain = true)
public class FePartnerTicket implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 伙伴名称文本 */
    private String partner;

    /** 工单类型自由文本 */
    private String type;

    /** 工单标题 */
    private String title;

    /** partner_ticket_priority：high / medium / low */
    private String priority;

    /** partner_ticket_status：open / assigned / resolved */
    private String status;

    /** 处理人姓名文本 */
    private String assignee;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long ownerId;

    private String ownerName;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    private String deptName;

    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer version;

    private String remark;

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