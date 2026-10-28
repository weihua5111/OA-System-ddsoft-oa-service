package org.flowengine.crm.domain.entity;

import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import org.flowengine.crm.domain.support.CrmNumberSerializer;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.crm.domain.common.JsonbTextSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * CRM 商机。
 * 20261026-chenweihua：商机是销售管道的唯一载体，客户、联系人、产品报价都挂在它下面；
 * 订单由商机转出（转出后商机置赢单），所以商机一旦赢单就不再是「还在谈的单子」。
 *
 * <p><b>金额用 BigDecimal</b>：报价要按分累加，double 的二进制误差会在多产品汇总时
 * 出现 0.01 级别的偏差，前端展示与合同金额对不上。
 *
 * <p><b>客户名 / 联系人名冗余落库</b>：列表页要展示客户与联系人，逐行回查关联表就是 N+1，
 * 关联表一多就把列表页拖垮；冗余列在写入那一刻取一次，之后直接读。
 *
 * <p>本实体为纯 POJO，<b>不带任何 MyBatis 注解</b>，表映射在 infrastructure 侧的
 * FeCrmOpportunityPO + Converter。
 */
@Data
@Accessors(chain = true)
public class FeCrmOpportunity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 雪花主键，JSON 里按字符串输出，避免 JS number 丢精度后「按 id 查不到记录」 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 商机编号 */
    private String oppNo;

    /** 商机名称 */
    private String oppName;

    /** 所属客户 */
    private Long customerId;

    /** 客户名称（冗余列，列表页直接读，不回查客户表） */
    private String customerName;

    /** 联系人 */
    private Long contactId;

    /** 联系人姓名（冗余列） */
    private String contactName;

    /** 商机金额 */
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal amount;

    /** 销售阶段：initial / need / quote / negotiate / won / lost */
    private String stage;

    /** 赢率百分比 0~100 */
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer probability;

    /** 商机状态：open 进行中 / won 赢单 / lost 输单 */
    private String status;

    /**
     * 产品报价，jsonb 文本（契约 §2.1 形状：productId / productName / price / quantity / amount）。
     * 20261026-chenweihua：出参用 JsonbTextSerializer 还原成数组，前端按契约形状直接用。
     */
    @JsonSerialize(using = JsonbTextSerializer.class)
    private String products;

    /** 预计成交日期 */
    private LocalDate expectedCloseDate;

    /** 实际成交日期 */
    private LocalDate actualCloseDate;

    /** 输单原因 */
    private String lossReason;

    /** 负责人 */
    private Long ownerId;

    /** 负责人姓名（冗余列） */
    private String ownerName;

    /** 归属部门 */
    private Long deptId;

    /** 协作人，jsonb 文本（契约 §2.1 形状：userId / name） */
    @JsonSerialize(using = JsonbTextSerializer.class)
    private String team;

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
