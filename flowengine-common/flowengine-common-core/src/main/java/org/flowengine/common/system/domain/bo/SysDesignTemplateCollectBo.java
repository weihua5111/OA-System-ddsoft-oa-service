package org.flowengine.common.system.domain.bo;

import lombok.Data;
import java.io.Serializable;

@Data
public class SysDesignTemplateCollectBo implements Serializable {
    private Long collectId;
    private Long userId;
    private String templateId;
    private String status;
    
    // Additional fields used by controllers
    private Boolean collected;
}
