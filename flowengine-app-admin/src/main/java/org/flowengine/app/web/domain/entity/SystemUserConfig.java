package org.flowengine.app.web.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 用户配置实体（/svc/basic 设置页：基础/通知/IM/悬浮/右键菜单/工作台设置）
 * <p>每用户每种配置类型只有一条记录，configContent 存储完整 JSON 字符串。</p>
 *
 * @author flowengine
 */
@Data
@TableName("system_user_config")
public class SystemUserConfig implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 用户ID */
    private Long userId;

    /** 配置类型：site-基础设置, notification-通知设置, im-IM设置, workbench-工作台设置, float-悬浮配置, contextmenu-右键菜单配置 */
    private String configType;

    /** 配置内容（JSON 字符串） */
    private String configContent;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}