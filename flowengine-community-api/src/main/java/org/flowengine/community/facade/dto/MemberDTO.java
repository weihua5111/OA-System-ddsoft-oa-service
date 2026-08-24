package org.flowengine.community.facade.dto;

/**
 * 项目成员DTO
 *
 * @author 陈伟华
 */
public record MemberDTO(
    String userId,
    String userName,
    String userPhoto,
    String type,
    Integer sort
) {
}
