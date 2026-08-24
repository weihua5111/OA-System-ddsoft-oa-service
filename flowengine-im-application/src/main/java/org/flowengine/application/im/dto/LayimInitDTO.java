package org.flowengine.application.im.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * LayIM 初始化响应 DTO（兼容前端 LayIM）
 */
public record LayimInitDTO(
    UserDTO mine,
    List<FriendGroupDTO> friend,
    List<GroupDTO> group,
    List<SysMsgDTO> system,
    List<SysMsgDTO> offline
) {

    public record UserDTO(
        String id,
        String username,
        String avatar,
        String sign,
        String status
    ) {}

    public record FriendGroupDTO(
        String groupname,
        String id,
        List<UserDTO> list
    ) {}

    public record GroupDTO(
        String id,
        String groupname,
        String avatar,
        String status
    ) {}

    public record SysMsgDTO(
        String id,
        String from,
        String to,
        String type,
        String content,
        String cid,
        LocalDateTime timestamp,
        String read_state,
        String content_type
    ) {}
}
