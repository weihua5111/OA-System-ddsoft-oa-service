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
 * 专项商机（契约 05 卷 §5.2 opportunity 族 / 附录 A.100.9，真源 demo/opportunity.ts Opportunity）。
 * 20261116-chenweihua：owner 档，自有归属列；owner 为我方负责人文本列（与归属 ownerId 并存）；
 * 与桥接 FePartnerJointOpportunity 是两套形状，不复用。日期对外 yyyy-MM-dd 文本。
 */
@Data
@Accessors(chain = true)
public class FePartnerOpportunity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 商机编号（服务端生成 OPP+雪花） */
    private String oppNo;

    /** 商机名称 */
    private String title;

    /** 报备伙伴主档 id（必须 qualified） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;

    /** 客户名称 */
    private String customerName;

    /** 区域 */
    private String region;

    /** 产品线 */
    private String line;

    /** 预计金额（万元） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal expectedAmount;

    /** opp_stage：lead / qualified / proposal / negotiation / won / lost */
    private String stage;

    /** 来源：伙伴报备 / 自拓 / 转介绍 / 市场活动 */
    private String source;

    /** 我方负责人姓名文本 */
    private String owner;

    /** 创建日期 yyyy-MM-dd（业务字段） */
    private String createdAt;

    /** 预计关闭日期 yyyy-MM-dd */
    private String expectedCloseAt;

    /** 关闭时记录（赢单/丢单原因） */
    private String closeNote;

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
