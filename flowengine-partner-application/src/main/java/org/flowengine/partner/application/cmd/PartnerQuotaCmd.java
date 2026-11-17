package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 提货配额新建/修改入参（契约 04 卷 §4.6.1/§4.6.5，附录 A.100.22 QuotaInput，company 档）。
 * 20261116-chenweihua：quotaNo 可空（空则自动 QUA-{年}-{序号}）；
 * PUT 保守部分更新——只收 quotaNo/region/line/period/limitAmount/remark，
 * 不收 usedAmount（只由占用/释放流水回写）与 status（走 freeze 动作）；
 * limitAmount 变更走 adjust 同守卫并写 change_log 留痕（§4.9 注明）。
 */
@Data
public class PartnerQuotaCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    /** 配额编号（可空：空则自动生成；非空查重） */
    private String quotaNo;

    /** 伙伴 id（新建必填） */
    private Long partnerId;

    /** 提货区域（新建必填） */
    private String region;

    /** 提货产品线（新建必填） */
    private String line;

    /** 提货期间 yyyy-MM（新建必填） */
    private String period;

    /** 配额上限（万元，不能为负） */
    private BigDecimal limitAmount;

    /** 备注 */
    private String remark;

    /** 乐观锁版本号：修改必带 */
    private Integer version;
}