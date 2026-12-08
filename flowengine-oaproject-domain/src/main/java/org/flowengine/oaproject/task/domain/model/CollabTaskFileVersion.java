package org.flowengine.oaproject.task.domain.model;

import java.time.LocalDateTime;

/**
 * CollabTaskFileVersion 持久化对象契约。
 *
 * <p>PO 实现本接口，使 application 只依赖领域抽象。
 * 字段与 PO 一一对应，避免转换层引入行为差异。
 *
 * <p>本接口无注解、无框架依赖；MyBatis-Plus 元数据仍由 infrastructure 侧 PO 上的注解提供。
 */
public interface CollabTaskFileVersion {

    Long getId();

    void setId(Long value);

    Long getTaskId();

    void setTaskId(Long value);

    Long getAttachmentId();

    void setAttachmentId(Long value);

    Integer getVersionNo();

    void setVersionNo(Integer value);

    String getFileName();

    void setFileName(String value);

    String getFileUrl();

    void setFileUrl(String value);

    Long getFileSize();

    void setFileSize(Long value);

    String getFileType();

    void setFileType(String value);

    String getHashCode();

    void setHashCode(String value);

    Long getUploadBy();

    void setUploadBy(Long value);

    LocalDateTime getUploadTime();

    void setUploadTime(LocalDateTime value);

    Integer getDelFlag();

    void setDelFlag(Integer value);
}
