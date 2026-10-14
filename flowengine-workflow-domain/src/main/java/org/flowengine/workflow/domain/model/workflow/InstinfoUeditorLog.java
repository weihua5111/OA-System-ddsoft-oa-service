package org.flowengine.workflow.domain.model.workflow;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 文档编辑器审阅记录领域模型（对应 fe_wf_instinfo_ueditor_log 表）。
 *
 * <p>20261014-A0-2 第 6 批新增：InstinfoUeditorService 从直连 infrastructure
 * InstinfoUeditorLogMapper/InstinfoUeditorLogPO 改为走
 * {@code InstinfoUeditorLogRepository} 端口后，PO 不再出 infrastructure。
 * 字段与 {@code InstinfoUeditorLogPO} 逐字同名同序（含 templateId / ipAddress），
 * 因为 {@code getReviewLog} 的返回值会被 Controller 转 VO 交给前端，改名即破坏 JSON 契约。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InstinfoUeditorLog {

    /** 主键 */
    private Long id;

    /** 流程实例ID */
    private String instId;

    /** 模板ID */
    private String templateId;

    /** 操作类型: view-查看, edit-编辑 */
    private String operationType;

    /** 操作人 */
    private String operator;

    /** 操作时间 */
    private LocalDateTime operateTime;

    /** IP地址 */
    private String ipAddress;

    /** 删除标志: 0-正常, 1-已删除 */
    private Integer delFlag;
}
