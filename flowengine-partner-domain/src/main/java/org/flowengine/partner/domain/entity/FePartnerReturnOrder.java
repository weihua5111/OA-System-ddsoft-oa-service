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
 * 采购退货单（契约 02 卷 §2.1 通用资源 returnOrder / 附录 A.28，真源 demo/business.ts）。
 *
 * <p>srm.vue 通用实体工作区消费的独立 owner 档。
 * 状态 apply/approved/refunded，工作流流转（retWf：apply→approved→refunded）
 * 由前端按钮发起 PUT 改 status，后端只做枚举合法性校验。金额万元。</p>
 */
@Data
@Accessors(chain = true)
public class FePartnerReturnOrder implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;
    /** 退货单号 RET2026+序号 */
    private String retNo;
    /** 关联采购订单号 */
    private String poNo;
    /** 供应商名称 */
    private String supplier;
    /** 退货事由 */
    private String reason;
    /** 退货金额（万元） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal amount;
    /** 退货类型（如 退货+红字发票） */
    private String type;
    /** 状态：apply/approved/refunded */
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