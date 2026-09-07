package org.flowengine.system.domain.vo;

import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.system.domain.SysDesignTemplate;

import java.io.Serial;
import java.util.Date;
import java.util.List;

/**
 * 设计模板 VO
 *
 * @author 陈伟华
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class SysDesignTemplateVo extends SysDesignTemplate {

    @Serial
    private static final long serialVersionUID = 1L;

    private String id;

    private String templateName;

    private String name;

    private String templateCode;

    private String description;

    private String preview;

    private String previewImages;

    private String data;

    private String templateData;

    private String category;

    private String categoryName;

    private String extraJson;

    private String extraConfig;

    private Integer sort;

    private String isPublic;

    private String isSystem;

    private Long useCount;

    private Long collectCount;

    private Integer score;

    private String status;

    private String sourceFormId;

    private Long userId;

    private String userName;

    private String tenantId;

    private Date createTime;

    private Date updateTime;

    private Boolean collected;

    /**
     * 允许访问的角色ID列表（JSON数组解析后）
     */
    private List<Long> allowedRoleList;

    /**
     * 允许访问的部门ID列表（JSON数组解析后）
     */
    private List<Long> allowedDeptList;
}