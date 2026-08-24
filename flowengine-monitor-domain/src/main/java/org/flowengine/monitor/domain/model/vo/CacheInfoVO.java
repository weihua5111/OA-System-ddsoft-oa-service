package org.flowengine.monitor.domain.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.Map;

/**
 * 缓存信息视图对象
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "缓存信息视图对象")
public class CacheInfoVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "缓存类型（redis/local）")
    private String cacheType;

    @Schema(description = "缓存名称")
    private String cacheName;

    @Schema(description = "缓存键数量")
    private long size;

    @Schema(description = "命中率")
    private double hitRate;

    @Schema(description = "命中次数")
    private long hits;

    @Schema(description = "未命中次数")
    private long misses;

    @Schema(description = "驱逐次数")
    private long evictions;

    @Schema(description = "额外属性")
    private Map<String, Object> attributes;
}
