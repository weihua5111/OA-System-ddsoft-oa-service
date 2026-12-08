package org.flowengine.oaproject.task.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import org.flowengine.oaproject.task.domain.model.CollabTaskFileVersion;

/**
 * 文件版本持久化实体（collab_task_file_version，B-P3-05）
 *
 */
@Data
@TableName("collab_task_file_version")
public class CollabTaskFileVersionPO implements CollabTaskFileVersion, Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 关联任务ID */
    private Long taskId;

    /** 关联附件ID（可空=无源附件直传） */
    private Long attachmentId;

    /** 版本号（同任务同附件递增） */
    private Integer versionNo;

    /** 文件名 */
    private String fileName;

    /** 文件URL */
    private String fileUrl;

    /** 文件大小 */
    private Long fileSize;

    /** 文件类型 */
    private String fileType;

    /** 内容摘要 */
    private String hashCode;

    /** 上传人 */
    private Long uploadBy;

    /** 上传时间 */
    private LocalDateTime uploadTime;

    @TableLogic
    private Integer delFlag;
}