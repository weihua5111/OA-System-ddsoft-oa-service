package org.flowengine.community.infrastructure.oa.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * OA项目看板PO
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_oa_project_panel")
@KeySequence("fe_oa_project_panel_seq")
public class FeOaProjectPanelPO extends OaBasePO {

    @TableField("project_id")
    private String projectId;

    @TableField("panel_name")
    private String panelName;

    @TableField("panel_type")
    private String panelType;

    @TableField("description")
    private String description;

    @TableField("sort")
    private Integer sort;
}
