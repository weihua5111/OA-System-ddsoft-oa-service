package org.flowengine.community.application.knowledge.dto;

import java.util.List;
import java.util.Map;

/**
 * 知识栏目权限设置请求 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record KnowledgeColumnPermissionRequest(
        String columnId,

        List<UserPermissionDTO> users
) {

    /**
     * 用户权限 DTO
     */
    public record UserPermissionDTO(
            String userId,
            String userName,
            Integer type
    ) {
    }
}
