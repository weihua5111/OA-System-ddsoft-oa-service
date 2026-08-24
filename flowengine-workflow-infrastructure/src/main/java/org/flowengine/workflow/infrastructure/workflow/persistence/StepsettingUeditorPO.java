package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 编辑器组建设置 - 对应 oa_stepsetting_ueditor 表
 */
@Data
@TableName("fe_wf_stepsetting_ueditor")
public class StepsettingUeditorPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 流程ID */
    private String procId;

    /** 步骤ID */
    private String stepId;

    /** 表单编辑器ID */
    private String formEditorId;

    /** 编辑器类型 */
    private String editorType;

    /** 是否必填: 0-否, 1-是 */
    private Integer required;

    /** 排序 */
    private Integer sort;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 删除标志: 0-正常, 1-已删除 */
    private Integer delFlag;
}
