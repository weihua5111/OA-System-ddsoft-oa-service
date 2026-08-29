package org.flowengine.common.system.domain.vo;

import lombok.Data;
import java.io.Serializable;

@Data
public class SysDesignWorkspaceVo implements Serializable {
    private Long workspaceId;
    private String workspaceName;
    private String workspaceCode;
    private String description;
    private String globalSettings;
    private String userPreferences;
    private String status;
}
