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
 * 投标供应商（契约 06 卷 §6.5，表 fe_tender_supplier，附录 A.100.25 TenderSupplier）。
 * 20261117-chenweihua：categories 准入品类 ProjectCategory[]、qualifications {name,validTo}[] 落 text 列。
 * grade A/B/C/D；creditScore 0–100；blacklisted 风险黑名单（报名拦截源）；orgType 制造商/贸易商/服务商。附录未列 version。
 */
@Data
@Accessors(chain = true)
public class FeTenderSupplier implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    private String name;

    private String shortName;

    /** 准入品类 ProjectCategory[] JSON */
    @JsonSerialize(using = JsonTextSerializer.class)
    private String categories;

    /** 资质 {name,validTo}[] JSON */
    @JsonSerialize(using = JsonTextSerializer.class)
    private String qualifications;

    private String grade;

    /** 信用分 0–100 */
    private Integer creditScore;

    private Boolean blacklisted;

    private String contact;

    private String orgType;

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