package org.flowengine.common.system.domain.bo;

import lombok.Data;
import java.io.Serializable;

@Data
public class SysDesignPageBo implements Serializable {
    private Long pageId;
    private Long workspaceId;
    private String pageName;
    private String pageCode;
    private String pageType;
    private String status;
}
