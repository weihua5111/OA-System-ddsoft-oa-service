package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.Date;

@Data
@TableName("sys_design_page_version")
public class SysDesignPageVersion implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    private String pageId;

    private String label;

    private String version;

    private String payload;

    private String source;

    private String data;

    private String snapshot;

    private Long createdAt;

    private Long createBy;

    @TableField(fill = FieldFill.INSERT)
    private Date createTime;
}