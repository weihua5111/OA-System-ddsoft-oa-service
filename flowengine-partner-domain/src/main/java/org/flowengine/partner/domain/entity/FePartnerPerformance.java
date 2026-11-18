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
 * 绩效快照（契约 05 卷 §5.1 桥接 performance / 附录 A.31，真源 demo/business.ts Performance）。
 * 20261116-chenweihua：owner 档；supplier 为名称文本（bdb 形状无 partnerId）；
 * 与专项记分卡 FePartnerScorecard 是两套形状，不复用。
 */
@Data
@Accessors(chain = true)
public class FePartnerPerformance implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 供应商名称文本 */
    private String supplier;

    /** 质量得分 0–100 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal q;

    /** 成本得分 0–100 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal c;

    /** 交付得分 0–100 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal d;

    /** 服务得分 0–100 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal s;

    /** 总分 0–100 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal total;

    /** 绩效等级文本（A–E） */
    private String grade;

    /** 环比变化（可为负） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal trend;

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