package org.flowengine.application.im.dto;

import java.util.List;

/**
 * 新增：好友列表DTO
 */
public record FriendListDTO(
    java.util.List<AttentionDTO> attentionList,
    java.util.List<String> mutualUserIds,
    int totalCount
) {
}
