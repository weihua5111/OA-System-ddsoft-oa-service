package org.flowengine.hr.application.attendance.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 假期余额账本追加入参（前端 HrLeaveBalanceLog，types/api/hr/attendance.ts L64-71）。
 * 20261117-chenweihua：只增不改不删（照 B0 只增三表口径，仓储端口无 update/delete）；
 * 契约 time 字段映射实体 logTime 列；amount 发生额恒正数（天），方向由 kind 表达；
 * 操作人服务端取登录人（防伪造），不接受入参。
 */
@Data
public class HrLeaveBalanceLogCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 所属余额 hr_leave_balance.id（必填） */
    private Long balanceId;

    /** 账目类型：grant 发放 / deduct 扣减 / freeze 冻结 / unfreeze 解冻 / settle 结算（必填） */
    private String kind;

    /** 发生额（天，正数；必填） */
    private BigDecimal amount;

    /** 发生时刻 YYYY-MM-DD HH:mm[:ss]（契约 time，缺省当前时刻） */
    private String time;

    /** 来源单据标识（hr_att_request.id；历史结转无单据可溯则空） */
    private String sourceDoc;

    /** 备注 */
    private String remark;
}
