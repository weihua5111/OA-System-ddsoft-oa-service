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
 * 返利政策（价盘族，契约 03 卷附录 A.100.6 RebatePolicy，真源 demo/pricebook.ts policySeed）。
 * 20261116-chenweihua：start/end 映射 policy_start/policy_end 列（避开 SQL 保留字）；
 * rate 为计提比率 0–1。company 档：政策跨分公司统一。契约未提供政策 list/CRUD 端点，
 * 本实体只经绑定政策动作与种子数据使用（迁移 28 六条政策种子开箱即用）。
 */
@Data
@Accessors(chain = true)
public class FePartnerPriceRebatePolicy implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    private String name;

    /** partner_policy_type：rebate / spif / ship_debit */
    private String type;

    /** 计提比率 0–1 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal rate;

    /** partner_policy_base：sell_in / sell_out */
    private String base;

    /** 政策开始日 yyyy-MM-dd（映射 policy_start） */
    private String start;

    /** 政策结束日 yyyy-MM-dd（映射 policy_end） */
    private String end;

    /** partner_policy_status：active / expired / draft */
    private String status;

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