package org.flowengine.app.web.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 系统标签栏配置实体
 *
 * @author 陈伟华
 */
@Data
@TableName("system_tabbar_config")
public class SystemTabbarConfig implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private String name;

    /** 配置键 */
    private String configKey;

    /** 生效用户 */
    private String effectiveUser;

    /** 生效部门 */
    @TableField("effective_dept")
    private String effectiveDepartment;

    /** 生效角色 */
    private String effectiveRole;

    /** 是否启用 */
    private Integer enabled;

    /** 是否默认 */
    private Integer isDefault;

    /** 是否自定义按钮 */
    private Integer customButton;

    /** 按钮高度 */
    private Integer buttonHeight;

    /** 标签栏按钮JSON */
    private String tabBarButtons;

    /** 自定义按钮JSON */
    private String customButtons;

    @TableField(fill = FieldFill.INSERT)
    private Long createUser;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableLogic
    private Integer delFlag;
}
