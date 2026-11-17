package org.flowengine.partner.procurement.domain.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.partner.domain.common.JsonTextSerializer;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 开标记录（契约 06 卷 §6.5，表 fe_tender_opening，附录 A.100.25 OpeningRecord）。
 * 20261117-chenweihua：records 唱标 {supplierName,quoteAmount,at}[]、disqualified 废标 {supplierName,reason}[] 落 text 列。
 * openedAt 带小时。开标后预建评标记录（空 committee/scores/deviations）。附录未列 version。
 */
@Data
@Accessors(chain = true)
public class FeTenderOpening implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long projectId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long lotId;

    private String openedAt;

    private String host;

    /** 唱标记录 {supplierName,quoteAmount,at}[] JSON */
    @JsonSerialize(using = JsonTextSerializer.class)
    private String records;

    /** 废标 {supplierName,reason}[] JSON */
    @JsonSerialize(using = JsonTextSerializer.class)
    private String disqualified;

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