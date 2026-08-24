package org.flowengine.home.application.home.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

/**
 * 缓存统计 VO
 */
@Data
@Builder
@Schema(description = "缓存统计 VO")
public class CacheStatsVO {

    @Schema(description = "常用联系人数量")
    private Integer oftenCount;

    @Schema(description = "收藏用户数量")
    private Integer favoriteCount;

    @Schema(description = "分组数量")
    private Integer groupCount;

    @Schema(description = "面板配置数量")
    private Integer panelCount;
}
