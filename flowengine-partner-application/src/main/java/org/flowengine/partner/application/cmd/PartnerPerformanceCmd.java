package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 绩效快照新增/修改入参（契约 05 卷 §5.1 桥接 performance / 附录 A.31，owner 档）。
 * 20261116-chenweihua：supplier 是供应商名称文本（非 id 引用）；Q/C/D/S/total/trend 缺省 0；
 * grade 为等级自由文本（A–E），缺省空串。
 */
@Data
public class PartnerPerformanceCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    /** 供应商名称（必填） */
    private String supplier;

    /** 质量得分 0–100（缺省 0） */
    private BigDecimal q;

    /** 成本得分 0–100（缺省 0） */
    private BigDecimal c;

    /** 交付得分 0–100（缺省 0） */
    private BigDecimal d;

    /** 服务得分 0–100（缺省 0） */
    private BigDecimal s;

    /** 总分 0–100（缺省 0） */
    private BigDecimal total;

    /** 绩效等级文本（A–E，缺省空串） */
    private String grade;

    /** 环比变化（可为负，缺省 0） */
    private BigDecimal trend;

    /** 备注 */
    private String remark;

    /** 乐观锁版本号：修改必带 */
    private Integer version;
}