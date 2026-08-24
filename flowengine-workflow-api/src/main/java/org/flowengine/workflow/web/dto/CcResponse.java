package org.flowengine.workflow.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 抄送响应DTO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Schema(name = "CcResponse", description = "抄送响应")
public record CcResponse(
        @Schema(description = "是否成功")
        boolean success,

        @Schema(description = "抄送数量")
        int ccCount,

        @Schema(description = "抄送列表")
        List<CcUserInfo> ccList
) {
    @Schema(name = "CcUserInfo", description = "抄送用户信息")
    public record CcUserInfo(
            @Schema(description = "用户ID")
            String userId,

            @Schema(description = "用户名称")
            String userName,

            @Schema(description = "抄送ID")
            Long ccId
    ) {}

    public static CcResponse success(int ccCount, List<CcUserInfo> ccList) {
        return new CcResponse(true, ccCount, ccList);
    }

    public static CcResponse fail() {
        return new CcResponse(false, 0, List.of());
    }
}
