package org.flowengine.form.domain.model.aggregate;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 表单模板聚合根
 *
 * @author 陈伟华
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("fe_form_template")
public class FormTemplate implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private String id;

    /** 模板名称 */
    private String name;

    /** 模板描述 */
    private String description;

    /** 封面图片 */
    private String coverImage;

    /** 缩略图 */
    private String thumbnail;

    /** 分类ID */
    private String categoryId;

    /** 设计内容（JSON） */
    private String designContent;

    /** Schema内容（JSON） */
    private String schemaContent;

    /** 发布状态: private-私有, public-公开 */
    private String publishStatus;

    /** 状态: active-正常, deleted-已删除 */
    private String status;

    /** 使用次数 */
    private Integer useCount;

    /** 收藏次数 */
    private Integer favoriteCount;

    /** 标签（逗号分隔） */
    private String tags;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;

    /** 发布时间 */
    private LocalDateTime publishTime;

    @TableLogic
    private Integer delFlag;
}
