package org.flowengine.im.domain.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * IM群组VO
 *
 * @author 陈伟华
 */
@Data
public class IMGroupVO {

    private Long id;

    private String groupName;

    private String groupAvatar;

    private String groupDesc;

    private Long ownerId;

    private String status;

    private LocalDateTime createTime;
}
