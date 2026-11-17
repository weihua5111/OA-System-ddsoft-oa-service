package org.flowengine.partner.procurement.domain.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.partner.domain.common.JsonTextSerializer;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 投标文件（契约 06 卷 §6.5，表 fe_tender_bid，附录 A.100.25 Bid）。
 * 20261117-chenweihua：唯一带 version 的核心资源（新建 1，递交递增 + 乐观锁）。
 * status draft/encrypted/submitted/opened/withdrawn/rejected/disqualified；逾期递交先落 rejected+原因再报 code500。
 * clarifications 澄清往来落 text 列；rejectReason 仅本人可见。encryptedAt/submittedAt 带小时。
 */
@Data
@Accessors(chain = true)
public class FeTenderBid implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long registrationId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long projectId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long lotId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long supplierId;

    private String techFile;

    private String bizFile;

    private String encryptedAt;

    private String submittedAt;

    /** 乐观锁版本号（新建 1，递交递增） */
    private Integer version;

    private String status;

    /** 投标报价（万元） */
    private BigDecimal quoteAmount;

    /** 澄清往来 JSON 数组 */
    @JsonSerialize(using = JsonTextSerializer.class)
    private String clarifications;

    private String rejectReason;

    @JsonIgnore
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