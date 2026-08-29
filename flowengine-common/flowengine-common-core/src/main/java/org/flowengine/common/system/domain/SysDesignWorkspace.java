package org.flowengine.common.system.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.IdType;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.domain.BaseEntity;

@Data
@EqualsAndHashCode(callSuper = false)
@TableName("sys_design_workspace")
public class SysDesignWorkspace extends BaseEntity {
    /**
     * 工作空间ID
     */
    @TableId(value = "workspace_id", type = IdType.ASSIGN_ID)
    private Long workspaceId;
    private String workspaceCode;
    private String description;
    private String globalSettings;
    private String userPreferences;
    private String status;
}
