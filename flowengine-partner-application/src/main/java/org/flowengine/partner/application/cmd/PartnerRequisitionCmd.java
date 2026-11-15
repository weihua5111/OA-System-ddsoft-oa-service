package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 请购单新增/修改入参（契约 02 卷 §2.1 通用资源 requisition / 附录 A.27，
 * 真源 demo/srm-schema.ts reqFields）。
 *
 * <p>必填 dept/material/qty/budget/needDate（demo 表单 required 口径，文案「{label}为必填项」）；
 * qty/budget 不能为负；reqNo 缺省按 REQ2026+序号 生成，指定则查重；
 * status 枚举校验（draft/approved/sourced），缺省 draft。工作流流转（reqWf）由前端 PUT 改 status，
 * 后端不做状态机守卫。修改必带 id/version，null 字段不改。</p>
 *
 * @author flowengine
 */
@Data
public class PartnerRequisitionCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（修改必带） */
    private Long id;
    /** 乐观锁版本号（修改必带） */
    private Integer version;

    /** 需求单号（缺省系统生成） */
    private String reqNo;
    /** 需求部门（必填） */
    private String dept;
    /** 物料/服务名称（必填） */
    private String material;
    /** 数量（必填，不能为负） */
    private BigDecimal qty;
    /** 预算（万元，必填，不能为负；超预算需升级审批） */
    private BigDecimal budget;
    /** 需求日期 yyyy-MM-dd（必填） */
    private String needDate;
    /** 状态：draft/approved/sourced（缺省 draft） */
    private String status;
    /** 申请人姓名（选填） */
    private String requester;
    private String remark;

    /** 归属（可选覆盖，缺省当前登录人/部门） */
    private Long ownerId;
    private String ownerName;
    private Long deptId;
    private String deptName;
}