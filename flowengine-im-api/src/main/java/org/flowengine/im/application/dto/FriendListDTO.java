package org.flowengine.im.application.dto;

import java.util.List;

/**
 * 20260328-陈伟华-新增：好友列表DTO
 */
public record FriendListDTO(
    List<AttentionDTO> attentionList,
    List<String> mutualUserIds,
    int totalCount
) {
}