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
 * @author Devin
 * @date 2026-09-04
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
}
