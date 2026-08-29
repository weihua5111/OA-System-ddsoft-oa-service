package org.flowengine.common.system.domain.bo;

import lombok.Data;
import java.io.Serializable;

@Data
public class SysDesignWorkspaceBo implements Serializable {
    private Long workspaceId;
    private String workspaceName;
    private String workspaceCode;
    private String description;
    private String globalSettings;
    private String userPreferences;
    private String status;
}
