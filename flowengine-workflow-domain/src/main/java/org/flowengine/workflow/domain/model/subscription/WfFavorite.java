package org.flowengine.workflow.domain.model.subscription;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 流程收藏领域模型（对应 fe_wf_favorite 表只读子集）。
 *
 * <p>20261014-A0-2 第 6 批新增：SubscriptionApplicationService 从直连
 * SubscriptionInfraService（返回 WfFavoritePO）改为走 SubscriptionGateway 端口后，
 * PO 不再出 infrastructure，按 PO 字段集（含拼写）平移到领域模型。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Data
public class WfFavorite {

    /** 主键 */
    private Long id;

    /** 收藏ID */
    private String favoriteId;

    /** 收藏类型: PROCESS_DEF-流程定义, PROCESS_INST-流程实例 */
    private String favoriteType;

    /** 流程定义Key */
    private String procKey;

    /** 流程定义ID */
    private String procId;

    /** 流程定义名称 */
    private String procName;

    /** 流程实例ID */
    private String instId;

    /** 流程实例名称 */
    private String instName;

    /** 收藏用户ID */
    private String userId;

    /** 收藏用户昵称 */
    private String userName;

    /** 收藏夹名称 */
    private String folderName;

    /** 收藏状态: ACTIVE-有效, REMOVED-已移除 */
    private String status;

    /** 收藏时间 */
    private LocalDateTime favoriteTime;

    /** 移除时间 */
    private LocalDateTime removeTime;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 租户ID */
    private Long tenantId;

    /** 删除标志: 0-正常, 1-已删除 */
    private Integer delFlag;
}
