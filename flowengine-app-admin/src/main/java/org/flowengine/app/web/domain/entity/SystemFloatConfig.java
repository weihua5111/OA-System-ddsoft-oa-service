package org.flowengine.app.web.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 悬浮窗配置实体
 */
@Data
@TableName("system_float_config")
public class SystemFloatConfig implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private String name;

    private String effectiveUser;
    private String effectiveDepartment;
    private String effectiveRole;

    private Integer enabled;
    private Integer floatEnabled;
    private Integer allowDrag;
    private Integer allowDrag2;
    private Integer showText;
    private String floatBgColor;
    private String fontSize;
    private String borderRadius;
    private String floatWidth;
    private Integer customFloatApp;
    private String customFloatApps;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    private String createUser;
    private String updateUser;
    private Long tenantId;

    @TableLogic
    private Integer delFlag;
}
