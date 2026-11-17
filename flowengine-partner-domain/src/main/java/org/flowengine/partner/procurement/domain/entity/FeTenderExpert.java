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
 * 评标专家（契约 06 卷 §6.5，表 fe_tender_expert，附录 A.100.25 TenderExpert）。
 * 20261117-chenweihua：status active/idle/disabled；drawCount 累计抽取次数（成功 +1）。
 * avoidHistory {supplierId,reason}[] 落 text 列（抽取命中本标段投标供应商则剔除）。附录未列 version。
 */
@Data
@Accessors(chain = true)
public class FeTenderExpert implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    private String name;

    private String org;

    private String major;

    private String title;

    private String status;

    private Integer drawCount;

    /** 回避历史 {supplierId,reason}[] JSON */
    @JsonSerialize(using = JsonTextSerializer.class)
    private String avoidHistory;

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