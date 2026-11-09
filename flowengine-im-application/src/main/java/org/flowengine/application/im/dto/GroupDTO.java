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
    /** 群应用 JSON（新建群时选择的应用，形如 [{"id":"1","name":"审批","icon":""}]） */
    private String appListJson;
    /** 群应用编码串（逗号分隔，兼容旧字段） */
    private String apps;
    /** 群文件夹ID（未配置为 null） */
    private String folderId;
    /** 群文件夹名称（未配置为 null） */
    private String folderName;
    /** 是否全员禁言（true 时仅群主/管理员可发言） */
    private boolean allMuted;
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
