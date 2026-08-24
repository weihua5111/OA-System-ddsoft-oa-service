package org.flowengine.workflow.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

/**
 * 抄送阅读时间更新请求DTO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Schema(name = "CcReadTimeRequest", description = "抄送阅读时间更新请求")
public record CcReadTimeRequest(
        @Schema(description = "被抄送人ID")
        @NotNull(message = "用户ID不能为空")
        String userId
) {}
