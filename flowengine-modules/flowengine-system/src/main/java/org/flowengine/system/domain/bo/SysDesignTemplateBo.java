package org.flowengine.system.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.system.domain.SysDesignTemplate;

import java.io.Serial;
import java.util.List;

/**
 * 设计模板 BO
 *
 * @author 陈伟华
 */
@Data
public class SysDesignTemplateBo extends SysDesignTemplate {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotBlank(message = "模板名称不能为空")
    @Size(max = 100, message = "模板名称长度不能超过100个字符")
    private String templateName;

    private String name; // 别名，兼容旧API

    private String templateCode;

    @Size(max = 500, message = "描述长度不能超过500个字符")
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

    /**
     * 允许访问的角色ID列表
     */
    private List<Long> allowedRoleList;

    /**
     * 允许访问的部门ID列表
     */
    private List<Long> allowedDeptList;

    /**
     * 是否已收藏（用于前端展示）
     */
    private Boolean isFavorited;

    /**
     * 分页页码
     */
    private Integer pageNum;

    /**
     * 分页大小
     */
    private Integer pageSize;

    /**
     * Tab类型：all-所有模板, my-我的模板, favorited-收藏的模板
     */
    private String tabType;
}