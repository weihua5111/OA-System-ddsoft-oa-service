package org.flowengine.app.web.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.domain.BaseEntity;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 新标签页应用布局表 newtab_app_layout
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("newtab_app_layout")
public class NewtabAppLayout extends BaseEntity implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 该表只管理 userId/zone/layoutData/updateTime，其他 BaseEntity 字段在表中不存在
     */
    @TableField(exist = false)
    private Long createBy;

    @TableField(exist = false)
    private Long createDept;

    @TableField(exist = false)
    private LocalDateTime createTime;

    @TableField(exist = false)
    private Long updateBy;

    private Long userId;

    /**
     * 区域标识: app/dock/sidebar-top/sidebar-bottom/topbar-left/topbar-right
     */
    private String zone;

    /**
     * 布局数据(JSON数组)
     */
    private String layoutData;
}
