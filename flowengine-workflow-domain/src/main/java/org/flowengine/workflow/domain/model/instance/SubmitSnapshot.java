package org.flowengine.workflow.domain.model.instance;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 提交快照领域模型（对应 fe_wf_submit_snapshot 表）。
 *
 * <p>20261014-A0-2 第 6 批新增：SubmitSnapshotService 从直连 infrastructure
 * SubmitSnapshotMapper/SubmitSnapshotPO 改为走 {@code SubmitSnapshotRepository} 端口后，
 * PO 不再出 infrastructure。字段与 {@code SubmitSnapshotPO} 逐字同名同序
 * （含 beforeJson / afterJson / dbStateJson / healthy / issues / createdAt），
 * 因为 {@code listSnapshots} 的返回值由 Controller 直接序列化给前端，改名即破坏 JSON 契约。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SubmitSnapshot {

    /** 主键 */
    private Long id;

    /** 实例ID */
    private String instId;

    /** 任务ID */
    private String taskId;

    /** 步骤ID */
    private String stepId;

    /** 操作用户ID */
    private String userId;

    /** 动作 */
    private String action;

    /** 前状态JSON */
    private String beforeJson;

    /** 后状态JSON */
    private String afterJson;

    /** 数据库状态JSON */
    private String dbStateJson;

    /** 是否健康 */
    private Boolean healthy;

    /** 问题列表（分号分隔） */
    private String issues;

    /** 创建时间 */
    private LocalDateTime createdAt;
}
