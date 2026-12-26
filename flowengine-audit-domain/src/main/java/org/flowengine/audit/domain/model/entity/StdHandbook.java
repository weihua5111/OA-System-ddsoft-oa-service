package org.flowengine.audit.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 内控手册版本（年度 + 版本号；发布后快照不可变）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class StdHandbook extends AuditEntity {

    private Integer year;

    private Integer versionNo;

    private String title;

    /** DRAFT / REVIEWING / PUBLISHED / OBSOLETE */
    private String status;

    private LocalDateTime publishedAt;

    private String signoffJson;

    private String snapshotHash;

    private String remark;
}
