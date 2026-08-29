package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.Date;

/**
 * 设计模板实体
 *
 * @author 陈伟华
 */
@Data
@TableName("sys_design_template")
public class SysDesignTemplate implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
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

    /**
     * 允许访问的角色ID列表，JSON数组格式，如: [1,2,3]
     */
    private String allowedRoles;

    /**
     * 允许访问的部门ID列表，JSON数组格式，如: [10,20,30]
     */
    private String allowedDepts;

    @TableField(fill = FieldFill.INSERT)
    private Long createDept;

    @TableField(fill = FieldFill.INSERT)
    private Long createBy;

    @TableField(fill = FieldFill.INSERT)
    private Date createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Long updateBy;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Date updateTime;

    private String delFlag;

    private String remark;
}