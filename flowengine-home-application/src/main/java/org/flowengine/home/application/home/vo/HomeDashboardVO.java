package org.flowengine.home.application.home.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * 首页仪表盘聚合 VO
 */
@Data
@Builder
@Schema(description = "首页仪表盘聚合 VO")
public class HomeDashboardVO {

    @Schema(description = "面板配置")
    private Map<String, Object> panel;

    @Schema(description = "收藏分组列表（含用户数量）")
    private List<Map<String, Object>> groups;

    @Schema(description = "常用联系人列表")
    private List<Map<String, Object>> oftenUsers;

    @Schema(description = "未读消息数量")
    private Integer unreadCount;

    @Schema(description = "执行时间（ms）")
    private Long executionTimeMs;
}
