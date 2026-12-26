package org.flowengine.audit.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * RCM 发布版本快照（不可变，用于追溯年度控制矩阵口径）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class RcmVersion extends AuditEntity {

    private String rcmId;

    private Integer versionNo;

    private Integer itemCount;

    private String snapshotJson;

    private String publishedBy;

    private LocalDateTime publishedAt;
}