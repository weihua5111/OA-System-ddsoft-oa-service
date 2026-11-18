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
 * 承接方案（契约 05 卷 §5.8 专项族 exit，表 fe_partner_successor_plan）。
 * 20261116-chenweihua：运行期产生，不补业务种子。
 *
 * <p>纯 POJO；对外字段以附录 A.100.17 为准
 * （id/exitId/partnerId/successorId/category/share/status/note/createdAt/confirmedAt）。
 * share 承接比例 0–1（同案件合计≤1）；createdAt/confirmedAt 日期粒度 yyyy-MM-dd，String 承接，PO date 列。
 * partnerId 为退出方（借父案件派生），successorId 为承接方（须 qualified 且≠退出方）。
 *
 * <p>proposed 待确认 →（confirm）confirmed 已确认 →（activate）active 承接生效；proposed 可（remove）逻辑删。
 */
@Data
@Accessors(chain = true)
public class FePartnerSuccessorPlan implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 所属退出案件 id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long exitId;

    /** 退出方伙伴主档 id（借父案件派生） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;

    /** 承接方伙伴主档 id（须 qualified 且≠退出方） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long successorId;

    /** successor_category：region/product/customer/service */
    private String category;

    /** 承接比例 0–1（同案件合计≤1） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal share;

    /** successor_status：proposed/confirmed/active */
    private String status;

    /** 承接说明 */
    private String note;

    /** 登记日期 yyyy-MM-dd */
    private String createdAt;

    /** 确认日期 yyyy-MM-dd */
    private String confirmedAt;

    /** 乐观锁版本号：新建置 1，修改必带 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer version;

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