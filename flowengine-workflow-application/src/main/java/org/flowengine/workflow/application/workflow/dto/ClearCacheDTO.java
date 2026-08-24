package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serializable;

/**
 * 清理缓存请求DTO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Schema(description = "清理缓存请求DTO")
@Data
public class ClearCacheDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 用户ID（可选，为空则清除所有缓存）
     */
    @Schema(description = "用户ID（可选，为空则清除所有缓存）")
    private String userId;

    /**
     * 缓存类型: user-用户缓存, group-分组缓存, overall-全局缓存, all-所有缓存
     */
    @Schema(description = "缓存类型: user-用户缓存, group-分组缓存, overall-全局缓存, all-所有缓存")
    private String cacheType;

    /**
     * 是否清理统计缓存
     */
    @Schema(description = "是否清理统计缓存")
    private Boolean clearStatistics;

    /**
     * 是否清理流程实例缓存
     */
    @Schema(description = "是否清理流程实例缓存")
    private Boolean clearInstance;

    /**
     * 是否清理任务缓存
     */
    @Schema(description = "是否清理任务缓存")
    private Boolean clearTask;
}
