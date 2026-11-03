package org.flowengine.crm.application.cmd;

import lombok.Data;
import org.flowengine.crm.domain.enums.CrmDocDomainEnum;

/**
 * CRM 单据详情组装入参（BP-04）。
 *
 * <p>20261104-chenweihua：六个域的单据类型各不相同（订单 / 回款 / 退款 / 报销 / 工单 / 任务），
 * 但「详情要给什么」是同一套：单据主体 + 当前状态 + 可执行动作 + 审批轨迹。
 * 本 Cmd 就是那套共同部分的入参 —— 各域服务把自己查到的单据塞进来，
 * 由 {@code CrmDocDetailApplicationService} 统一补齐其余部分。
 */
@Data
public class CrmDocDetailCmd {

    /** 单据域 */
    private CrmDocDomainEnum domain;

    /** 单据 id */
    private Long docId;

    /** 当前状态码 */
    private String status;

    /** 单据主体（各域自己的类型） */
    private Object doc;

    /** 关联审批单 id；为空时按 biz_type + biz_id 反查最近的一张 */
    private Long approvalId;

    /** 单据归属人 id（负责人 / 申请人）；用于判定「撤销审批」这类本人动作 */
    private Long ownerId;
}
