package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 对账单新增/修改入参（契约 02 卷 §2.1 通用资源 reconciliation / 附录 A.24，
 * 真源 demo/srm-schema.ts recFields）。
 *
 * <p>demo 表单无必填项（忠实复刻）；recNo 缺省按 REC2026+序号 生成，指定则查重；
 * amount 不能为负；status 枚举校验（draft/sent/confirmed/disputed），缺省 draft。
 * 工作流流转（recWf）由前端 PUT 改 status，后端不做状态机守卫。修改必带 id/version。</p>
 *
 * @author flowengine
 */
@Data
public class PartnerReconciliationCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（修改必带） */
    private Long id;
    /** 乐观锁版本号（修改必带） */
    private Integer version;

    /** 对账单号（缺省系统生成） */
    private String recNo;
    /** 供应商名称 */
    private String supplier;
    /** 对账期间 yyyy-MM */
    private String period;
    /** 对账金额（万元，不能为负） */
    private BigDecimal amount;
    /** 状态：draft/sent/confirmed/disputed（缺省 draft） */
    private String status;
    private String remark;

    /** 归属（可选覆盖，缺省当前登录人/部门） */
    private Long ownerId;
    private String ownerName;
    private Long deptId;
    private String deptName;
}