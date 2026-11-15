package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 价格协议新增/修改入参（契约 02 卷 §2.1 通用资源 priceAgreement / 附录 A.20，
 * 真源 demo/srm-schema.ts paFields）。
 *
 * <p>必填 material/supplier/price/validTo（demo 表单 required 口径，文案「{label}为必填项」）；
 * taxRate 选填 0–0.13；currency 缺省 CNY；无状态字段。修改必带 id/version，null 字段不改。</p>
 *
 * @author flowengine
 */
@Data
public class PartnerPriceAgreementCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（修改必带） */
    private Long id;
    /** 乐观锁版本号（修改必带） */
    private Integer version;

    /** 物料名称（必填） */
    private String material;
    /** 供应商名称（必填，demo 真源为名称字符串） */
    private String supplier;
    /** 含税单价（万元/件，必填，不能为负） */
    private BigDecimal price;
    /** 税率（0–1，选填，上限 0.13） */
    private BigDecimal taxRate;
    /** 币种（缺省 CNY） */
    private String currency;
    /** 阶梯价说明（如 1000+ 阶梯） */
    private String tier;
    /** 生效日期 yyyy-MM-dd（选填） */
    private String validFrom;
    /** 有效期至 yyyy-MM-dd（必填） */
    private String validTo;
    private String remark;

    /** 归属（可选覆盖，缺省当前登录人/部门） */
    private Long ownerId;
    private String ownerName;
    private Long deptId;
    private String deptName;
}