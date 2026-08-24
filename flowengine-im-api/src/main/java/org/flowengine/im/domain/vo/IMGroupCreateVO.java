package org.flowengine.im.domain.vo;

import lombok.Data;

import java.util.List;

/**
 * IM群组创建VO
 *
 * @author 陈伟华
 */
@Data
public class IMGroupCreateVO {

    private String groupName;

    private String groupAvatar;

    private String groupDesc;

    private Long ownerId;

    private String ownerName;

    private List<Long> memberIds;

    private List<IMGroupMemberCreateVO> members;
}
