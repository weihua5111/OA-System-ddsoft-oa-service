package org.flowengine.im.dto;

import jakarta.validation.constraints.Size;

/**
 * Custom List Update Command
 *
 * @author 陈伟华
 */
public record CustomListUpdateDTO(
    @Size(max = 100, message = "List name max 100 characters")
    String listName,

    @Size(max = 500, message = "List icon URL max 500 characters")
    String listIcon,

    @Size(max = 20, message = "List color max 20 characters")
    String listColor,

    Integer listOrder,

    Boolean isPublic,

    Boolean allowSearch,

    Integer maxMembers,

    @Size(max = 500, message = "Remark max 500 characters")
    String remark
) {
}
