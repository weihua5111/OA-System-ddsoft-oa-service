package org.flowengine.system.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** 文件版本视图。 */
@Data
public class SysOssVersionVo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    private Long versionId;
    private Long ossId;
    private String originalName;
    private String url;
    private Long fileSize;
    private Integer versionNo;
    private String changeType;
    private Long createdBy;
    private LocalDateTime createdAt;
}