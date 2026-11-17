package org.flowengine.partner.procurement.domain.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.partner.domain.common.JsonTextSerializer;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 招标项目（契约 06 卷 §6.5，表 fe_tender_project，附录 A.100.25 TenderProject）。
 * 20261117-chenweihua：纯 POJO；对外字段以附录为准。附录未列 version ⇒ 无 version、不做乐观锁。
 * orgId 外部组织引用键（org01–org06，String）；milestones/lotIds 落 text 列挂 JsonTextSerializer 出参数组。
 * createdAt 日期粒度 yyyy-MM-dd；金额万元 BigDecimal plain。
 */
@Data
@Accessors(chain = true)
public class FeTenderProject implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 项目编号 ZB2026NNNN */
    private String code;

    private String name;

    /** 五分类 goods_operating/service_operating/goods_engineering/service_engineering/construction_engineering */
    private String category;

    /** 采购方式 public_tender/invited_tender/competitive_negotiation/single_source/inquiry */
    private String method;

    /** 预算金额（万元） */
    private BigDecimal budget;

    /** 招标估算价（万元），保证金上限基数 */
    private BigDecimal estimate;

    /** 最高限价（万元） */
    private BigDecimal cap;

    /** 项目状态 13 态 */
    private String status;

    /** 采购人组织引用键 */
    private String orgId;

    private String orgName;

    private Integer planYear;

    private String owner;

    /** 立项日期 yyyy-MM-dd */
    private String createdAt;

    private String description;

    /** 里程碑 Milestone[] JSON */
    @JsonSerialize(using = JsonTextSerializer.class)
    private String milestones;

    /** 标段 id 列表 string[] JSON */
    @JsonSerialize(using = JsonTextSerializer.class)
    private String lotIds;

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