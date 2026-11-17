package org.flowengine.partner.procurement.domain.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.partner.domain.common.JsonTextSerializer;
import org.flowengine.partner.procurement.domain.model.TenderAwardHandover;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 定标与公示（契约 06 卷 §6.5，表 fe_tender_award，附录 A.100.25 Award）。
 * 20261117-chenweihua：status approving/approved/notified/publicity/objected/archived。
 * 公示期≥3 日（publicityStart/publicityEnd 日期粒度）；objections {at,reason,result?}[] 落 text 列。
 * handover 可选对象（类型化子对象，null 安全）：移交只回传 id 不写既有模块。附录未列 version。
 */
@Data
@Accessors(chain = true)
public class FeTenderAward implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long projectId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long lotId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long winnerId;

    private String supplierName;

    /** 中标金额（万元） */
    private BigDecimal awardAmount;

    private String approvedBy;

    private String approvedAt;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long noticeId;

    /** 公示开始 yyyy-MM-dd */
    private String publicityStart;

    /** 公示结束 yyyy-MM-dd */
    private String publicityEnd;

    private String status;

    /** 异议 {at,reason,result?}[] JSON */
    @JsonSerialize(using = JsonTextSerializer.class)
    private String objections;

    /** 移交 {contractId?,orderId?,at}（可空对象） */
    private TenderAwardHandover handover;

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