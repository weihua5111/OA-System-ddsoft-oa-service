package org.flowengine.oaproject.task.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 任务附件持久化实体（collab_task_attachment）。
 *
 * <p>真实文件落盘复用项目 file/file-library 能力，本表保存任务与文件的映射关系
 * 及访问信息；permission：download 可下载 / preview 仅预览。
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@TableName("collab_task_attachment")
public class CollabTaskAttachmentPO implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long taskId;

    /** 关联 file 库文件ID(可为空) */
    private Long fileId;

    private String fileName;

    private String fileUrl;

    private Long fileSize;

    /** 文件MIME类型 */
    private String fileType;

    /** 访问权限 download/preview */
    private String permission;

    private Long uploadBy;

    private String uploadByName;

    private LocalDateTime createTime;

    @TableLogic
    private Integer delFlag;
}