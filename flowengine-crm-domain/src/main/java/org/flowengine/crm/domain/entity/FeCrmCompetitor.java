package org.flowengine.crm.domain.entity;

import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import org.flowengine.crm.domain.support.CrmNumberSerializer;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * CRM 竞争对手。
 * 20261026-chenweihua：竞争对手是全员共享的情报资料，不归属某一个销售 ——
 * 所以归属人可空，列表也不按登录人收敛：把竞争对手情报收进个人名下，
 * 等于让竞争对手分析只存在于一个人的脑子里，换人接手当事人就得从头再采一遍。
 *
 * <p><b>本实体是纯 JavaBean</b>：不带任何表映射注解，表映射与持久化对象都放在基础设施侧。
 */
@Data
@Accessors(chain = true)
public class FeCrmCompetitor implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 雪花主键，JSON 侧按字符串输出，避免 JS number 丢精度后按 id 查不到记录 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 竞争对手编号，留空时由服务端按雪花 id 生成 */
    private String competitorNo;

    /** 竞争对手名称 */
    private String competitorName;

    /** 官网地址 */
    private String website;

    /** 所属行业 */
    private String industry;

    /** 企业规模 */
    private String scale;

    /** 省份 */
    private String province;

    /** 城市 */
    private String city;

    /** 公司简介 */
    private String companyIntro;

    /** 对方优势 */
    private String advantage;

    /** 对方劣势 */
    private String disadvantage;

    /** 应对策略 */
    private String strategy;

    /** 负责人 id，可空：竞争对手情报默认全员共享 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long ownerId;

    /** 负责人姓名（冗余列，列表页直接读） */
    private String ownerName;

    /** 归属部门 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    /** 备注 */
    private String remark;

    /** 逻辑删除标记：0 有效 / 1 已删除 */
    private String delFlag;

    /** 租户号 */
    private String tenantId;

    /** 版本号 */
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer version;

    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
}
