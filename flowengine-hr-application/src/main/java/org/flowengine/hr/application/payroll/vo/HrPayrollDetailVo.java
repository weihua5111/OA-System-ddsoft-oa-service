package org.flowengine.hr.application.payroll.vo;

import lombok.Data;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import org.flowengine.hr.domain.common.JsonBlockSerializer;
import org.flowengine.hr.domain.payroll.entity.HrPayrollDetail;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;

/**
 * 薪酬核算明细出参（契约 HrPayrollDetail，types/api/hr/payroll.ts L84-106）。
 * 20261117-chenweihua：空串↔null 互映射（T1 COMMENT）——receiptTime DB null → DTO 空串（未签收）；
 * taxProcess/items JSON 整块文本原样出参（照 T2 String 整块读写口径）；revision 出参保留（照 B1）。
 * 工资条=本人明细+计税过程（hr:pay:payslip 本人强制，越权防护 T4 权限层承接）；
 * 薪资金段展示门控 hr:payroll:salary:view 归 T4，本 VO 不做掩码（写入侧留痕掩码照 HrMasks 归 T5 专用端点）。
 */
@Data
public class HrPayrollDetailVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private static final DateTimeFormatter DATETIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** 主键（字符串出参防前端精度丢失） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 所属核算单 id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long runId;

    /** 员工 id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long userId;

    /** 应发合计（元） */
    private BigDecimal gross;

    /** 社保个人合计（元；不含公积金） */
    private BigDecimal socialPersonal;

    /** 公积金个人（元） */
    private BigDecimal housingFundPersonal;

    /** 本期个税预扣（元；累计预扣法钳 0 不退税） */
    private BigDecimal tax;

    /** 其他扣款（元） */
    private BigDecimal otherDeduction;

    /** 实发（元） */
    private BigDecimal net;

    /** 计税过程 JSON 整块文本（契约 taxProcess 七字段） */
    @JsonSerialize(using = JsonBlockSerializer.class)
    private String taxProcess;

    /** 薪资项快照 JSON 整块文本（契约 items [{name, amount, source}]） */
    @JsonSerialize(using = JsonBlockSerializer.class)
    private String items;

    /** 工资条是否签收（契约 receipt:boolean） */
    private Boolean receipt;

    /** 签收时刻 yyyy-MM-dd HH:mm:ss（未签收 → 空串） */
    private String receiptTime;

    /** 乐观锁版本号（出参保留，照 B1；签收写经 T5 专用端点） */
    private Integer revision;

    /** 备注 */
    private String remark;

    /**
     * 核算月份 yyyy-MM（B4-T2：仅 mine 本人工资条路径回填——明细表无 month 列，前端工资条卡片
     * 需按 run.month 展示月份而 employee 无 run 列表权；list/detail 等其他路径恒 null 不出参语义不变）。
     */
    private String month;

    /** 实体 → VO（只读投影，无副作用） */
    public static HrPayrollDetailVo from(HrPayrollDetail entity) {
        HrPayrollDetailVo vo = new HrPayrollDetailVo();
        vo.setId(entity.getId());
        vo.setRunId(entity.getRunId());
        vo.setUserId(entity.getUserId());
        vo.setGross(entity.getGross());
        vo.setSocialPersonal(entity.getSocialPersonal());
        vo.setHousingFundPersonal(entity.getHousingFundPersonal());
        vo.setTax(entity.getTax());
        vo.setOtherDeduction(entity.getOtherDeduction());
        vo.setNet(entity.getNet());
        vo.setTaxProcess(entity.getTaxProcess());
        vo.setItems(entity.getItems());
        vo.setReceipt(entity.getReceipt());
        vo.setReceiptTime(entity.getReceiptTime() == null ? "" : entity.getReceiptTime().format(DATETIME));
        vo.setRevision(entity.getRevision());
        vo.setRemark(entity.getRemark());
        return vo;
    }
}
