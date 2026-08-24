package org.flowengine.admin.domain.model.business.special.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 系统登录配置实体
 *
 * @author ChenWeihua
 */
@Data
@Accessors(chain = true)
@TableName("oa_system_login_config")
public class SystemLoginConfigPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /** 系统ID */
    private String systemId;

    /** 配置Key */
    private String configKey;

    /** 配置值（JSON格式） */
    private String configValue;

    /** 配置类型: login-登录方式, style-样式配置 */
    private String configType;

    /** 排序号 */
    private Integer sortOrder;

    /** 状态: 1-启用 0-禁用 */
    private String status;

    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableLogic
    private String delFlag;

    private String tenantCode;

    // ==================== 常量 ====================
    public static final String CONFIG_TYPE_LOGIN = "login";
    public static final String CONFIG_TYPE_STYLE = "style";

    public static final String STATUS_ENABLED = "1";
    public static final String STATUS_DISABLED = "0";
}
