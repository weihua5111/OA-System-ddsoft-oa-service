package org.flowengine.admin.domain.model.market.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 应用市场-应用安装记录实体
 * 记录租户安装的应用
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
@TableName("fe_market_app_install")
public class MarketAppInstallEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 应用ID */
    private Long appId;

    /** 租户ID */
    private Long tenantId;

    /** 安装版本 */
    private String version;

    /** 安装状态：installing-安装中，installed-已安装，uninstalling-卸载中，uninstalled-已卸载 */
    private String status;

    /** 开始安装时间 */
    private LocalDateTime installTime;

    /** 完成安装时间 */
    private LocalDateTime completeTime;

    /** 卸载时间 */
    private LocalDateTime uninstallTime;

    /** 安装备注 */
    private String remark;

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

    public static final String STATUS_INSTALLING = "installing";
    public static final String STATUS_INSTALLED = "installed";
    public static final String STATUS_UNINSTALLING = "uninstalling";
    public static final String STATUS_UNINSTALLED = "uninstalled";
}

