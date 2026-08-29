package org.flowengine.common.system.domain.vo;

import lombok.Data;
import java.io.Serializable;

@Data
public class SysDesignPageVo implements Serializable {
    private Long pageId;
    private Long workspaceId;
    private String pageName;
    private String pageCode;
    private String pageType;
    private String status;
}
