package org.flowengine.admin.application.oa.project.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 任务附件DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class TaskAttachmentDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 附件ID */
    private String id;

    /** 任务ID */
    private String taskId;

    /** 文件名称 */
    private String fileName;

    /** 文件大小 */
    private Long fileSize;

    /** 文件类型 */
    private String fileType;

    /** 文件URL */
    private String fileUrl;

    /** 上传者ID */
    private Long createBy;

    /** 上传者名称 */
    private String createByName;

    /** 上传时间 */
    private String createTime;
}
