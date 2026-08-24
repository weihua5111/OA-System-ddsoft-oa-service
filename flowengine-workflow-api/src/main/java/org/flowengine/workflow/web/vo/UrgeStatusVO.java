package org.flowengine.workflow.web.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

/**
 * 催办状态VO
 *
 * @author 陈伟华 Developer
 * @since JDK 25
 */
@Schema(description = "催办状态")
public record UrgeStatusVO(
        @Schema(description = "最后催办时间")
        LocalDateTime lastUrgeTime,

        @Schema(description = "催办次数")
        int urgeCount,

        @Schema(description = "是否可以催办")
        boolean canUrge,

        @Schema(description = "下次可催办时间（当不能催办时）")
        LocalDateTime nextUrgeTime,

        @Schema(description = "提示消息")
        String message
) {
    public static UrgeStatusVO of(LocalDateTime lastUrgeTime, int urgeCount, boolean canUrge) {
        return new UrgeStatusVO(lastUrgeTime, urgeCount, canUrge, null, null);
    }

    public static UrgeStatusVO notAllowed(LocalDateTime lastUrgeTime, int urgeCount, LocalDateTime nextUrgeTime, String message) {
        return new UrgeStatusVO(lastUrgeTime, urgeCount, false, nextUrgeTime, message);
    }
}
