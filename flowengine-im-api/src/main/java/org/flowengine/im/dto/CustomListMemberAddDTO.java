package org.flowengine.im.dto;

import jakarta.validation.constraints.NotNull;

/**
 * Custom List Member Add Command
 *
 * @author 陈伟华
 */
public record CustomListMemberAddDTO(
    @NotNull(message = "User ID is required")
    Long userId,

    String userName,

    String userAvatar,

    String nickName,

    String remark,

    Integer memberOrder
) {
}
