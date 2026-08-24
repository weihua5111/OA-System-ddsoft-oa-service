package org.flowengine.im.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

/**
 * Group DTO (for IM API layer)
 *
 * @author 陈伟华
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class GroupDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String groupId;
    private String groupName;
    private String groupAvatar;
    private String groupNum;
    private String createUser;
    private Object createTime;
    private String groupStatus;
    private boolean start;
    private List<GroupMemberDTO> members;

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class GroupMemberDTO implements Serializable {
        private static final long serialVersionUID = 1L;
        
        private String groupId;
        private String userId;
        private String userName;
        private String avatar;
        private String position;
        private String role;
        private boolean isMuted;
        private boolean isOwner;
    }
}
