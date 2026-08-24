package org.flowengine.im.dto;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Custom List DTO
 *
 * @author 陈伟华
 */
public record CustomListDTO(
    String customListId,
    Long userId,
    String listName,
    String listIcon,
    String listColor,
    Integer listOrder,
    Boolean isPublic,
    Boolean allowSearch,
    Integer maxMembers,
    Integer memberCount,
    LocalDateTime createTime,
    LocalDateTime updateTime,
    String remark,
    List<CustomListMemberDTO> members
) implements Serializable {

    public record CustomListMemberDTO(
        Long id,
        String customListId,
        Long userId,
        String userName,
        String userAvatar,
        String nickName,
        String remark,
        Integer memberOrder,
        LocalDateTime addTime
    ) implements Serializable {
    }
}
