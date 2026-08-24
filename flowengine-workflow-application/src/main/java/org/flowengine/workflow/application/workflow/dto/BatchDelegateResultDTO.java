package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 批量代理任务结果DTO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "批量代理任务结果")
public class BatchDelegateResultDTO {

    @Schema(description = "总数")
    private Integer totalCount;

    @Schema(description = "成功数")
    private Integer successCount;

    @Schema(description = "失败数")
    private Integer failedCount;

    @Schema(description = "耗时(毫秒)")
    private Long elapsedMs;

    @Schema(description = "成功列表")
    private List<DelegateResultItem> successList;

    @Schema(description = "失败列表")
    private List<FailedItem> failedList;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "单个成功结果")
    public static class DelegateResultItem {
        @Schema(description = "任务ID")
        private String taskId;
        @Schema(description = "目标用户ID")
        private String targetUserId;
        @Schema(description = "是否成功")
        private Boolean success;
        @Schema(description = "成功消息")
        private String message;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "失败项")
    public static class FailedItem {
        @Schema(description = "任务ID")
        private String taskId;
        @Schema(description = "目标用户ID")
        private String targetUserId;
        @Schema(description = "错误消息")
        private String errorMessage;
    }
}