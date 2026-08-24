package org.flowengine.application.im.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * IM热点缓存DTO
 */
public record HotspotCacheDTO(
    String hotspotId,

    @NotBlank(message = "缓存键不能为空")
    @Size(max = 255, message = "缓存键长度不能超过255")
    String cacheKey,

    @NotBlank(message = "缓存值不能为空")
    String cacheValue,

    String cacheType,

    Long hitCount,

    Long lastAccessTime,

    Long expireTime
) {}
