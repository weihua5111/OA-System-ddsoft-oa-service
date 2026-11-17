package org.flowengine.partner.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * fe_partner_authorization 持久化对象（仅 infrastructure 可见，契约 00 §4）。
 * 20261116-chenweihua：regions/lines 为 JSON text 列；biz_updated_by/biz_updated_at 是业务列，
 * 与审计列 update_by/update_time 不同；partnerName 展示冗余不落库。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_authorization")
public class FePartnerAuthorizationPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private String authNo;
    private Long partnerId;
    private String grade;
    private String regions;
    private String lines;
    private LocalDate validFrom;
    private LocalDate validTo;
    private BigDecimal creditLimit;
    private String status;
    /** resume 恢复生效要清空暂停原因；全局 updateStrategy=NOT_NULL 会省略 null 列，必须 ALWAYS（crm 同口径） */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String suspendReason;
    private String terminateReason;
    private String bizUpdatedBy;
    private String bizUpdatedAt;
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