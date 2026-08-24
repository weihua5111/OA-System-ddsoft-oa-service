package org.flowengine.app.web.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 黑白名单配置实体
 */
@Data
@TableName("system_blacklist_whitelist_config")
public class SystemBlacklistWhitelistConfig implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private String name;

    private String effectiveUser;
    private String effectiveDepartment;
    private String effectiveRole;

    private Integer enabled;

    /** 黑名单URL列表JSON */
    private String blacklist;

    /** 白名单URL列表JSON */
    private String whitelist;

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
