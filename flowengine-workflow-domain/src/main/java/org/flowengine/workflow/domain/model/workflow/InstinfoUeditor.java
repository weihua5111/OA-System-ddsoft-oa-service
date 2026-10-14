package org.flowengine.workflow.domain.model.workflow;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 文档编辑器内容领域模型（对应 fe_wf_instinfo_ueditor 表）。
 *
 * <p>20261014-A0-2 第 6 批新增：InstinfoUeditorService 从直连 infrastructure
 * InstinfoUeditorMapper/InstinfoUeditorPO 改为走 {@code InstinfoUeditorRepository} 端口后，
 * PO 不再出 infrastructure。字段与 {@code InstinfoUeditorPO} 逐字同名同序，
 * 因为 {@code getLatestVersion}/{@code getAllVersions} 的返回值会被 Controller
 * 经 WorkflowPOConverter 转成 VO 交给前端，改名即破坏 JSON 契约。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InstinfoUeditor {

    /** 主键 */
    private Long id;

    /** 流程实例ID */
    private String instId;

    /** 对象ID */
    private String objectId;

    /** 主键ID */
    private String mainKeyId;

    /** 编辑器类型 */
    private String editorType;

    /** 编辑器内容 */
    private String content;

    /** 版本号 */
    private Integer version;

    /** 创建人 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新人 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 删除标志: 0-正常, 1-已删除 */
    private Integer delFlag;
}
