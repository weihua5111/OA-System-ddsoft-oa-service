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
 * 授信台账（契约 03 卷通用资源 credit / 附录 A.35，真源 demo/business.ts Credit）。
 * 20261116-chenweihua：limit 映射 credit_limit 列（避开 SQL 保留字）。
 * partnerId 可空（demo 行无伙伴引用）；新建授权副作用按 partnerId upsert 本台账
 * （limit＝该伙伴全部 active 授权 creditLimit 之和）。(partner_id) 未删除且非空行唯一。
 * owner 档独立归属。
 */
@Data
@Accessors(chain = true)
public class FePartnerCredit implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 关联伙伴 id（可空；授权副作用按此 upsert） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;

    private String dealer;

    /** 授信额度（万元，映射 credit_limit） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal limit;

    /** 已占用（万元） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal used;

    /** 账期（如 月结30） */
    private String terms;

    /** partner_credit_status：normal / warning / blocked */
    private String status;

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