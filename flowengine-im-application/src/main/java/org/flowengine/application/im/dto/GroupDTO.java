package org.flowengine.application.im.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 群组信息响应 DTO
 *
 * @author ChenWeihua
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GroupDTO {
    private String groupId;
    private String groupName;
    private String groupAvatar;
    private String groupNum;
    private String createUser;
    private LocalDateTime createTime;
    private String groupStatus;
    private boolean start;
    private List<GroupMemberDTO> members;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class GroupMemberDTO {
        private String groupId;
        private String userId;
        private String userName;
        private String userAvatar;
        private String position;
        private boolean isEstoppel;
    }
}
