package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 质检登记入参（契约 02 卷 §2.3 POST /partner/fulfillment/quality-check）。
 *
 * <p>20261115-chenweihua：兼容契约 {@code type/inspectQty/unqualifiedQty} 与
 * demo {@code checkType/inspectedQty/defectQty} 两套命名（别名分立字段，服务择取）。
 * result/concession 为 demo 真源必需字段（契约入参表省略，按 README 行为以分卷+demo 为准补齐）：
 * result 决定合格/不合格，concession 决定是否让步接收。
 */
@Data
public class PartnerQcCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（修改必带） */
    private Long id;
    /** 乐观锁版本号（修改必带） */
    private Integer version;

    private Long asnId;
    /** 检验类型（契约 type / demo checkType） */
    private String type;
    private String checkType;
    /** 结论 pass/conditional/fail */
    private String result;
    /** 检验数量（契约 inspectQty / demo inspectedQty） */
    private BigDecimal inspectQty;
    private BigDecimal inspectedQty;
    /** 不合格数量（契约 unqualifiedQty / demo defectQty） */
    private BigDecimal unqualifiedQty;
    private BigDecimal defectQty;
    /** 检验结论（必填） */
    private String conclusion;
    /** 检验员（必填） */
    private String inspector;
    /** 让步接收（不合格但仍收货） */
    private Boolean concession;
    /** 让步理由（concession=true 必填） */
    private String concessionReason;
}
