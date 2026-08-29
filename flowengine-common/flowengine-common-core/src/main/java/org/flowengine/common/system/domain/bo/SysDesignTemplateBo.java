package org.flowengine.common.system.domain.bo;

import lombok.Data;
import java.io.Serializable;

@Data
public class SysDesignTemplateBo implements Serializable {
    private Long templateId;
    private String templateName;
    private String templateCode;
    private String templateType;
    private String previewImages;
    private String templateData;
    private String category;
    private String status;
}
