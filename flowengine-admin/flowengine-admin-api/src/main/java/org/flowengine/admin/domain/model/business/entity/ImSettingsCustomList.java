package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;
import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * IM设置 - 列表自定义（首页快捷链接，设置页 8.7）
 * <p>对应前端 im-config.vue 的 imCustomList 配置项，前端通过 /admin/imCustomList/* 读写。
 * 注意：与 V2 联系人分组表 im_custom_list 字段模型不同（本表为快捷链接自定义），二者并存互不冲突。</p>
 *
 * @author WorkBuddy
 */
@Data
@Accessors(chain = true)
@TableName("im_settings_custom_list")
public class ImSettingsCustomList implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（前端以 customListId 作为删除主键） */
    @TableId(type = IdType.ASSIGN_ID)
    private String customListId;

    private String listName;
    private String photo;
    private String customListUrl;
    private Integer urlType;
    private String urlContent;
    private String authorityManagement;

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
}
