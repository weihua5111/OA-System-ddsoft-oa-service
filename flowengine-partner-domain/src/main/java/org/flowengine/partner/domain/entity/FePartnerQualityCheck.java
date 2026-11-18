package org.flowengine.partner.domain.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import tools.jackson.databind.annotation.JsonSerialize;
import org.flowengine.partner.domain.common.PartnerNumberSerializer;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 质检记录（履约域，契约 02 §2.3 / 附录 A.100.3，真源 demo/fulfillment.ts QualityCheck）。
 *
 * <p>让步接收（concession=true）必须留理由；结论 fail 且不让步 → ASN 自动拒收。
 * 通用桥接 /partner/qualityCheck 由本表投影简化形。owner/dept 随所属订单继承。
 */
@Data
@Accessors(chain = true)
public class FePartnerQualityCheck implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long asnId;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long poId;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;
    /** 检验类型（外观/尺寸/性能…） */
    private String checkType;
    /** pass/conditional/fail */
    private String result;
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal inspectedQty;
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal defectQty;
    private String conclusion;
    private String inspector;
    /** 检验日期 yyyy-MM-dd */
    private String checkedAt;
    /** 让步接收（不合格但仍收货） */
    private Boolean concession;
    private String concessionReason;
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