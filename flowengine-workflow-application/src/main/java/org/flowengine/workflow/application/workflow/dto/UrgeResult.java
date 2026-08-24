package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 催办结果DTO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "催办结果")
public class UrgeResult {
    @Schema(description = "是否成功")
    private boolean success;

    @Schema(description = "结果消息")
    private String message;

    @Schema(description = "成功催办人数")
    private int successCount;

    @Schema(description = "催办详情列表")
    private List<UrgeDetail> details;

    /**
     * 催办详情
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "催办详情")
    public static class UrgeDetail {
        @Schema(description = "被催办人ID")
        private String targetUserId;

        @Schema(description = "被催办人昵称")
        private String targetUserName;

        @Schema(description = "结果代码")
        private String resultCode;

        @Schema(description = "结果描述")
        private String resultDesc;

        @Schema(description = "结果消息")
        private String message;
    }
}