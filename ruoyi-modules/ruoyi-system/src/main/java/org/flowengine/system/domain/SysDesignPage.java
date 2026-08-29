package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.Date;

/**
 * 设计页面实体
 *
 * @author 陈伟华
 */
@Data
@TableName("sys_design_page")
public class SysDesignPage implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.INPUT)
    private String id;

    private String name;

    private String description;

    private Long userId;

    private String workspaceId;

    private String data;

    private String preview;

    private String category;

    private String extraJson;

    private Integer sort;

    private String status;

    private Integer width;

    private Integer height;

    private java.math.BigDecimal zoom;

    private Integer clip;

    private String objects;

    private String backgroundImage;

    private String parentId;

    /** 所属AI设计项目ID（空表示全局/未关联项目，兼容旧数据） */
    private String projectId;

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