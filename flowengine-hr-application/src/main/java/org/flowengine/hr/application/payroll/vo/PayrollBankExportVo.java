package org.flowengine.hr.application.payroll.vo;

import lombok.Data;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * 银行代发导出出参（前端 bank-export.vue exportRowsData 契约：姓名/银行卡/净 pay 三列整批）。
 * 20261117-chenweihua：银行文件含实发金额与银行卡全号明文——代发执行必需字段，
 * 仅 hr:pay:export 授权端点可出（Controller 复核）；屏上预览掩码是前端展示层职责。
 * 整批口径（TC-PAY-11）：rows=run 全量明细 1:1 投影，total=Σnet 与明细合计恒等（服务层断言）；
 * 缺员工档案/空卡号不阻断整批，warnings 提示人工复核补全（T9 Minor-4 口径）。
 * 导出留痕合计掩码入台账（HrMasks.salary），本 VO 明文不落台账。
 */
@Data
public class PayrollBankExportVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 核算单 id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long runId;

    /** 核算月份 yyyy-MM */
    private String month;

    /** 发放时刻 yyyy-MM-dd HH:mm:ss */
    private String paidTime;

    /** 导出笔数（=rows.size，整批） */
    private int count;

    /** 整批实发合计（元；TC-PAY-11 与明细 net 合计恒等） */
    private BigDecimal total;

    /** 复核警告（缺员工档案/空卡号计数提示，不阻断） */
    private List<String> warnings = new ArrayList<>();

    /** 银行代发逐笔行（姓名/银行卡全号/实发金额明文，列序由前端银行模板配置） */
    private List<BankRow> rows = new ArrayList<>();

    /** 银行代发行（前端 exportRowsData 投影：userName/bankCard/net；employeeNo 供复核） */
    @Data
    public static class BankRow implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        /** 员工 id */
        @JsonSerialize(using = ToStringSerializer.class)
        private Long userId;

        /** 姓名（缺档案以 userId 字符串占位，前端同口径） */
        private String userName;

        /** 工号（缺档案空串） */
        private String employeeNo;

        /** 银行卡号全号明文（代发必需；缺档案/未登记空串） */
        private String bankCard;

        /** 实发金额（元） */
        private BigDecimal net;
    }
}