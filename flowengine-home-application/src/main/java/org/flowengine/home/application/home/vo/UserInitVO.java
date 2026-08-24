package org.flowengine.home.application.home.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * 用户初始化聚合 VO
 */
@Data
@Builder
@Schema(description = "用户初始化聚合 VO")
public class UserInitVO {

    @Schema(description = "收藏分组列表（含用户数量）")
    private List<Map<String, Object>> groups;

    @Schema(description = "常用联系人分页数据")
    private Map<String, Object> oftenUsers;

    @Schema(description = "收藏用户分页数据")
    private Map<String, Object> favorites;

    @Schema(description = "用户配置信息")
    private Map<String, Object> config;
}
