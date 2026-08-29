package org.flowengine.common.system.domain.vo;

import lombok.Data;
import java.io.Serializable;
import java.util.List;

@Data
public class SysDesignTemplateVo implements Serializable {
    private Long templateId;
    private String templateName;
    private String templateCode;
    private String templateType;
    private String previewImages;
    private String templateData;
    private String category;
    private String status;

    /**
     * 允许访问的角色ID列表
     */
    private List<Long> allowedRoles;

    /**
     * 允许访问的部门ID列表
     */
    private List<Long> allowedDepts;
}
