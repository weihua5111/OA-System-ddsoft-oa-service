package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.Date;

@Data
@TableName("sys_design_template_collect")
public class SysDesignTemplateCollect implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private String id;
    private String templateId;
    private Long userId;
    @TableField(fill = FieldFill.INSERT)
    private Date createTime;
}