package org.flowengine.im.domain.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * IM群组成员VO
 *
 * @author 陈伟华
 */
@Data
public class IMGroupMemberVO {

    private Long id;

    private Long groupId;

    private Long userId;

    private String userName;

    private String role;

    private LocalDateTime joinTime;
}
