package org.flowengine.im.domain.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * IM群组详情VO
 *
 * @author 陈伟华
 */
@Data
public class IMGroupDetailVO {

    private Long id;

    private String groupName;

    private String groupAvatar;

    private String groupDesc;

    private Long ownerId;

    private String status;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    private Integer memberCount;

    private List<IMGroupMemberVO> members;
}
