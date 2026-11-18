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
 * 对账单（契约 02 卷 §2.1 通用资源 reconciliation / 附录 A.24，真源 demo/business.ts）。
 *
 * <p>srm/portal.vue 通用实体工作区消费的独立 owner 档。
 * 状态 draft/sent/confirmed/disputed，工作流流转（recWf：sent→confirmed/disputed）
 * 由前端按钮发起 PUT 改 status，后端只做枚举合法性校验。金额万元。</p>
 */
@Data
@Accessors(chain = true)
public class FePartnerReconciliation implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;
    /** 对账单号 REC2026+序号 */
    private String recNo;
    /** 供应商名称 */
    private String supplier;
    /** 对账期间 yyyy-MM */
    private String period;
    /** 对账金额（万元） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal amount;
    /** 状态：draft/sent/confirmed/disputed */
    private String status;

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