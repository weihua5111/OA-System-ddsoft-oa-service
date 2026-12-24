package org.flowengine.system.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** 文件回收站视图。 */
@Data
public class SysFileRecycleVo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    private Long recycleId;
    private Long ossId;
    private String originalName;
    private String url;
    private String status;
    private Long deletedBy;
    private LocalDateTime deletedAt;
    private LocalDateTime restoredAt;
    private LocalDateTime purgedAt;
}