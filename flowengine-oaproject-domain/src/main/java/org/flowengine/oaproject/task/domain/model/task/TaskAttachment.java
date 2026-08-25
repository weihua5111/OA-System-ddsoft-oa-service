package org.flowengine.oaproject.task.domain.model.task;

import lombok.Data;
import lombok.NoArgsConstructor;
import org.flowengine.domain.ValueObject;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Objects;

/**
 * 任务附件（值对象）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@NoArgsConstructor
public class TaskAttachment extends ValueObject<TaskAttachment> {

    private Long id;

    /** 所属任务ID */
    private Long taskId;

    /** 文件名称 */
    private String fileName;

    /** 文件大小（字节） */
    private Long fileSize;

    /** 文件URL */
    private String fileUrl;

    /** 文件类型/MIME */
    private String fileType;

    /** 上传者用户ID */
    private Long uploadUserId;

    /** 上传时间 */
    private LocalDateTime uploadTime;

    @Override
    public Object getValue() {
        return Arrays.asList(id, taskId, fileName, fileSize, fileUrl, fileType, uploadUserId, uploadTime);
    }

    @Override
    protected Object[] getValueComponents() {
        return new Object[] {id, taskId, fileName, fileSize, fileUrl, fileType, uploadUserId, uploadTime};
    }

    @Override
    protected Class<TaskAttachment> getType() {
        return TaskAttachment.class;
    }
}