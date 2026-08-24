package org.flowengine.im.dto;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * IM Session DTO
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
public class ImSessionDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String id;
    private String userId;
    private String userName;
    private String userPhoto;
    private String toUserId;
    private String toUserName;
    private String toUserPhoto;
    private String type;
    private String groupId;
    private LocalDateTime createTime;
    private LocalDateTime topingTime;
    private LocalDateTime lastChatTime;
    private Boolean isTop;
    private Integer unRead;
    private Boolean notDisturb;
    private Integer duration;
    private Boolean show;
}
