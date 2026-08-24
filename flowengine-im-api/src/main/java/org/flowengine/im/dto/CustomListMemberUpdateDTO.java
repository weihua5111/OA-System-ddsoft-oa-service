package org.flowengine.im.dto;

import jakarta.validation.constraints.NotNull;

/**
 * Custom List Member Update Command
 *
 * @author 陈伟华
 */
public record CustomListMemberUpdateDTO(
    String nickName,

    String remark,

    Integer memberOrder
) {
}
