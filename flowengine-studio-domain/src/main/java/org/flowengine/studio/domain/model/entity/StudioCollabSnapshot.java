package org.flowengine.studio.domain.model.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 房间压实后的页快照。加入时下发，避免重放全部历史。
 */
@Data
public class StudioCollabSnapshot {

    private String projectId;

    private Long seq;
    private String pages;
    private LocalDateTime updateTime;
}
