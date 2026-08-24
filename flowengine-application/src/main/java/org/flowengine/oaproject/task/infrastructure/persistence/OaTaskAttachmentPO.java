package org.flowengine.oaproject.task.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * OA任务附件持久化实体
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@TableName("oa_task_attachment")
public class OaTaskAttachmentPO implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableField(fill = FieldFill.INSERT)
    private Long createBy;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Long updateBy;
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    private Long id;
    private Long taskId;
    private String fileName;
    private String fileUrl;
    private Long fileSize;
    private String fileType;
    private String fileExt;
    private Boolean isImage;
    private Boolean isFile;
    private Boolean canDownload;
    private Long uploadUserId;
    private String uploadUserName;
    private LocalDateTime uploadTime;
    private String delFlag;
    private Long tenantId;
}
