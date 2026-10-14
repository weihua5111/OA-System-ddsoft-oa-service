package org.flowengine.workflow.domain.model.subscription;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 流程订阅领域模型（对应 fe_wf_subscribe 表只读子集）。
 *
 * <p>20261014-A0-2 第 6 批新增：SubscriptionApplicationService 从直连
 * SubscriptionInfraService（返回 WfSubscribePO）改为走 SubscriptionGateway 端口后，
 * PO 不再出 infrastructure，按 PO 字段集（含拼写）平移到领域模型。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Data
public class WfSubscribe {

    /** 主键 */
    private Long id;

    /** 订阅ID */
    private String subscribeId;

    /** 订阅类型: PROCESS_DEF-按流程定义, PROCESS_INST-按流程实例 */
    private String subscribeType;

    /** 流程定义Key */
    private String procKey;

    /** 流程定义ID */
    private String procId;

    /** 流程定义名称 */
    private String procName;

    /** 流程实例ID */
    private String instId;

    /** 订阅用户ID */
    private String userId;

    /** 订阅用户昵称 */
    private String userName;

    /** 订阅状态: ACTIVE-有效, INACTIVE-已取消 */
    private String status;

    /** 通知方式: IN_APP-站内信, SMS-短信, EMAIL-邮件, ALL-全部 */
    private String notifyTypes;

    /** 订阅时间 */
    private LocalDateTime subscribeTime;

    /** 取消时间 */
    private LocalDateTime unsubscribeTime;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 租户ID */
    private Long tenantId;

    /** 删除标志: 0-正常, 1-已删除 */
    private Integer delFlag;
}
