package org.flowengine.crm.domain.entity;

import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.crm.domain.support.CrmNumberSerializer;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * CRM 产品主数据。
 *
 * <p>20261031-chenweihua：原型《选择产品》左侧是三级分类树、右侧产品表有
 * 「产品名称 / 产品编号 / 标准单价 / 产品规格 / 备注信息」——
 * 而库里此前只有订单与商机里的 products jsonb 快照，
 * 快照只有下单当时的售价与数量，既没有分类，也没有成本价。
 *
 * <p><b>标准单价与成本单价是两件事</b>：标准单价是卖价（报价、订单金额用），
 * 成本单价是采购成本 —— 统计里的「销售成本 / 销售利润」只有靠成本单价才算得出来，
 * 没有它就只能拿售价当成本，利润恒为 0。
 *
 * <p><b>本实体是纯 JavaBean</b>：不带任何表映射注解，表映射与持久化对象都放在基础设施侧。
 */
@Data
@Accessors(chain = true)
public class FeCrmProduct implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 雪花主键，JSON 侧按字符串输出，避免 JS number 丢精度后按 id 查不到记录 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 产品编号 */
    private String productNo;

    /** 产品名称 */
    private String productName;

    /** 所属分类 id（对应 FeCrmProductCategory.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long categoryId;

    /** 所属分类名称（冗余列，列表页直接读，不回查分类表） */
    private String categoryName;

    /** 计量单位 */
    private String unit;

    /** 标准单价（销售价） */
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal standardPrice;

    /** 成本单价（采购成本）——「销售成本 / 销售利润」的口径来源 */
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal costPrice;

    /** 产品规格 */
    private String spec;

    /** 状态：active 启用 / inactive 停用 */
    private String status;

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
