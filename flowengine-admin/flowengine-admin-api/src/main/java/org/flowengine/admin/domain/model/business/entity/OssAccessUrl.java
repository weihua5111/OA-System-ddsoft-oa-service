package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 文件访问 URL（永久 + 临时）
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
@TableName("sys_oss_access_url")
public class OssAccessUrl implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long fileId;
    /** permanent / temporary */
    private String accessType;
    private String accessUrl;
    private LocalDateTime expiredTime;

    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableLogic
    private String delFlag;

    public static final String TYPE_PERMANENT = "permanent";
    public static final String TYPE_TEMPORARY = "temporary";
}