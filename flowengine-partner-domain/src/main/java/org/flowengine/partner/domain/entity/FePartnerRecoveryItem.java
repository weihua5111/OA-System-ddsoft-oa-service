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
 * 资产回收项（契约 05 卷 §5.8 专项族 exit，表 fe_partner_recovery_item）。
 * 20261116-chenweihua：运行期产生，不补业务种子。
 *
 * <p>纯 POJO；对外字段以附录 A.100.17 为准
 * （id/exitId/partnerId/type/name/quantity/amount/status/handler/note/settledAt）。
 * amount 金额万元（≥0）；quantity 正整数；settledAt 日期粒度 yyyy-MM-dd，String 承接，PO date 列。
 * partnerId 为退出方（借父案件派生）。
 *
 * <p>pending 待回收 →（handle）processing 回收中 →（recover）recovered 已回收；
 * pending/processing 可（write-off）written_off 已核销。结清口径 = recovered | written_off。
 */
@Data
@Accessors(chain = true)
public class FePartnerRecoveryItem implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 所属退出案件 id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long exitId;

    /** 退出方伙伴主档 id（借父案件派生） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;

    /** recovery_type：inventory/asset/tooling/document */
    private String type;

    /** 回收项名称 */
    private String name;

    /** 数量（正整数） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer quantity;

    /** 金额（万元，≥0） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal amount;

    /** recovery_status：pending/processing/recovered/written_off */
    private String status;

    /** 回收负责人 / 核销经办人 */
    private String handler;

    /** 回收说明 / 核销原因 */
    private String note;

    /** 结清日期 yyyy-MM-dd（回收/核销落当日） */
    private String settledAt;

    /** 乐观锁版本号：新建置 1，修改必带 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer version;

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