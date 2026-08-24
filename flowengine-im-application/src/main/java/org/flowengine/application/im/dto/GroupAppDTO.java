package org.flowengine.application.im.dto;

import java.time.LocalDateTime;

/**
 * 群组应用绑定DTO
 */
public record GroupAppDTO(
    String groupId,
    String appListJson,
    String apps,
    String start,
    LocalDateTime updateTime
) {}
