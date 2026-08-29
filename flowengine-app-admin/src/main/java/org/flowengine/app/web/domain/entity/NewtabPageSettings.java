package org.flowengine.app.web.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.domain.BaseEntity;
import java.io.Serializable;

/**
 * 新标签页页面设置配置表 newtab_page_settings
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("newtab_page_settings")
public class NewtabPageSettings extends BaseEntity implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * create_by/update_by 在 BaseEntity 中存在，但表使用 create_user 列名
     */
    @TableField(exist = false)
    private Long createBy;

    @TableField(exist = false)
    private Long createDept;

    @TableField(exist = false)
    private Long updateBy;

    private String name;
    private String configKey;
    private String effectiveUser;
    private String effectiveDept;
    private String effectiveRole;
    private Integer enabled;
    private Integer isDefault;

    // JSON配置字段
    private String appGridConfig;
    private String dockConfig;
    private String sidebarConfig;
    private String topbarLeftConfig;
    private String topbarRightConfig;
    private String folderConfig;
    private String backgroundConfig;

    @TableLogic
    private Integer delFlag;
    private String remark;
}
