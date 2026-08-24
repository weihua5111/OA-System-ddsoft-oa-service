package org.flowengine.community.infrastructure.oa.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * OA项目子阶段PO
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_oa_project_stage_child")
@KeySequence("fe_oa_project_stage_child_seq")
public class FeOaProjectStageChildPO extends OaBasePO {

    @TableField("stage_id")
    private String stageId;

    @TableField("child_name")
    private String childName;

    @TableField("progress")
    private Integer progress;

    @TableField("sort")
    private Integer sort;
}
