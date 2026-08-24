package org.flowengine.form.infrastructure.persistence.po;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 表单模板持久化对象
 * <p>
 * 对应数据库表 fe_form_template。
 *
 * @author 陈伟华
 * @date 2026-04-09
 */
@Getter
@Setter
@TableName("fe_form_template")
public class FormTemplatePO {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private String id;

    private String name;

    private String description;

    private String coverImage;

    private String thumbnail;

    private String categoryId;

    private String designContent;

    private String schemaContent;

    private String publishStatus;

    private String status;

    private Integer useCount;

    private Integer favoriteCount;

    private String tags;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;

    private LocalDateTime publishTime;

    @TableLogic
    private Integer delFlag;
}
