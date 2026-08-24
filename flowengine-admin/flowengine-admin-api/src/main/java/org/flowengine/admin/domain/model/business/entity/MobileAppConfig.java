package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 移动端整体配置（TabBar 走 sys_mobile_tabbar）
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
@TableName("sys_mobile_app_config")
public class MobileAppConfig implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String enablePush;
    private String enableLocation;
    private String enableCamera;
    private String enableMicrophone;
    private String autoDownload;
    private String wifiOnlyDownload;
    private Integer cacheSize;
    private Long tenantId;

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

    public static final String ON = "1";
    public static final String OFF = "0";
}