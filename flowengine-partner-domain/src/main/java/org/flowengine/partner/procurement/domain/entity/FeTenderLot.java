package org.flowengine.partner.procurement.domain.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;

/**
 * 标段（契约 06 卷 §6.5，表 fe_tender_lot，附录 A.100.25 TenderLot）。
 * 20261117-chenweihua：weights 由四个 numeric 列装配为 Map（price/tech/commercial/delivery，合计 1）。
 * registerDeadline/bidDeadline 带小时 yyyy-MM-dd HH:mm:ss；winnerId/awardAmount 定标后填充。附录未列 version。
 */
@Data
@Accessors(chain = true)
public class FeTenderLot implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long projectId;

    private String lotNo;

    private String title;

    private Integer itemCount;

    /** 标段预算（万元） */
    private BigDecimal budget;

    /** 最高限价（万元） */
    private BigDecimal cap;

    /** 评标办法 evaluated_lowest/comprehensive/lowest_price */
    private String evalMethod;

    /** 评分权重（price/tech/commercial/delivery，合计 1） */
    private Map<String, BigDecimal> weights;

    /** 报名截止 yyyy-MM-dd HH:mm:ss */
    private String registerDeadline;

    /** 投标截止 yyyy-MM-dd HH:mm:ss */
    private String bidDeadline;

    private String status;

    /** 中标供应商 id（定标后） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long winnerId;

    /** 中标金额（万元） */
    private BigDecimal awardAmount;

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