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
 * 交付里程碑（履约域，契约 02 §2.3 / 附录 A.100.3，真源 demo/fulfillment.ts DeliveryMilestone）。
 *
 * <p>{@code owner} 为里程碑负责人姓名（业务字段），区别于范围收敛用的 ownerId/deptId。
 * owner/dept 随所属订单继承。
 */
@Data
@Accessors(chain = true)
public class FePartnerDeliveryMilestone implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long poId;
    private String name;
    /** 计划完成日期 yyyy-MM-dd */
    private String planDate;
    /** 实际完成日期 yyyy-MM-dd */
    private String actualDate;
    /** pending/doing/done/delayed */
    private String status;
    /** 里程碑负责人姓名 */
    private String owner;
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