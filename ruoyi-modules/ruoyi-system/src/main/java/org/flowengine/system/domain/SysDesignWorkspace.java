package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.Date;

/**
 * 设计工作空间实体
 *
 * @author 陈伟华
 */
@Data
@TableName("sys_design_workspace")
public class SysDesignWorkspace implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    private String name;

    private String description;

    /**
     * 用户ID（bigint，关联 sys_user.id）
     */
    private Long userId;

    private String settings;

    /**
     * 20260810-陈伟华-新增：全局设置 JSON（对应前端 globalSettings，兼容 oa-jees… 全量保存格式）
     * 与 sys_config.getConfigByKey("system.title") 等系统级配置不同，这里存的是工作空间级别
     * （每用户）的设计器全局设置（如画布缩放、网格、主题色等）。
     */
    private String globalSettings;

    /**
     * 20260810-陈伟华-新增：用户偏好 JSON（对应前端 userPreferences）
     */
    private String userPreferences;

    private String extraJson;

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
