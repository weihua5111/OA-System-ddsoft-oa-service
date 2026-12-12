package org.flowengine.workflow.domain.model.definition;

import lombok.Data;
import lombok.Builder;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.time.LocalDateTime;

/**
 * 流程定义信息领域模型（对应 fe_wf_proc_info 表）
 * <p>
 * 部署流程模型时写入此表，记录每个流程定义版本的部署信息，
 * 包括 proc_id、key、version、部署 ID、启动步骤等。
 *
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProcInfo {

    /** 主键 */
    private Long id;

    /** 流程定义 ID（Flowable 生成的 proc_def_id） */
    private String procId;

    /** 流程键（对应 fe_wf_model.model_key） */
    private String procKey;

    /** Flowable 版本号 */
    private Integer version;

    /** 业务版本号（与 fe_wf_model.proc_version 同源） */
    private Integer procVersion;

    /** 流程名称 */
    private String name;

    /** 流程分类 ID */
    private Long cateid;

    /** 模型 ID（fe_wf_model.id） */
    private String modelid;

    /** 部署 ID（Flowable deployment id） */
    private String deployid;

    /** 启动步骤 ID（BPMN 中第一个 userTask 的 id） */
    private String stepid;

    /** 启动表单 ID */
    private String formid;

    /** 表单版本 */
    private String frmver;

    /** 创建人 */
    private String creator;

    /** 创建时间 */
    private LocalDateTime creatime;

    /** 流程描述 */
    private String description;

    /** 是否最新版本: 0-否, 1-是 */
    private Integer latest;

    /** 状态: 0-禁用, 1-启用 */
    private Integer status;

    /** 删除标志: 0-正常, 1-已删除 */
    private Integer delFlag;

    // ==================== AD-002 第九批补齐（ProcInfoPO 全 25 字段对齐） ====================
    // 补齐前 toDomain/toPO 漏这 7 个界面配置列；ExternalUse/ModelEditor 的
    // 整行读改写路径要求非 null 字段写回口径与旧 PO 直连一致，故平移补齐。
    // 既有读侧调用方不消费这些字段，写侧调用方从不设置（null 不进 SET），行为零变化。

    /** 发起页流程应用按钮开关 */
    private Integer startFlowAppButton;

    /** 是否显示 */
    private Integer isDisplay;

    /** 流程应用按钮 */
    private String flowAppButton;

    /** 自定义按钮 */
    private String customButton;

    /** 头部位置 */
    private String headPosition;

    /** 上下间距 */
    private String upAndDownSpacing;

    /** 原始角度 */
    private String originalAngle;
}
