package org.flowengine.admin.application.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.Map;

/**
 * 菜单徽标结果VO
 */
@Schema(description = "菜单徽标结果")
public class SysMenuBadgeResultVO {

    @Schema(description = "徽标数量映射")
    private Map<Long, Integer> badgeCounts;

    @Schema(description = "成功数量")
    private Integer successCount;

    @Schema(description = "失败数量")
    private Integer failCount;

    @Schema(description = "总数量")
    private Integer totalCount;

    public SysMenuBadgeResultVO() {}

    public Map<Long, Integer> getBadgeCounts() { return badgeCounts; }
    public void setBadgeCounts(Map<Long, Integer> badgeCounts) { this.badgeCounts = badgeCounts; }

    public Integer getSuccessCount() { return successCount; }
    public void setSuccessCount(Integer successCount) { this.successCount = successCount; }

    public Integer getFailCount() { return failCount; }
    public void setFailCount(Integer failCount) { this.failCount = failCount; }

    public Integer getTotalCount() { return totalCount; }
    public void setTotalCount(Integer totalCount) { this.totalCount = totalCount; }
}