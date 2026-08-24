package org.flowengine.community.infrastructure.oa.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * OA项目汇报子表PO
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_oa_project_report_child")
@KeySequence("fe_oa_project_report_child_seq")
public class FeOaProjectReportChildPO extends OaBasePO {

    @TableField("report_id")
    private String reportId;

    @TableField("child_content")
    private String childContent;

    @TableField("child_type")
    private String childType;

    @TableField("sort")
    private Integer sort;
}
