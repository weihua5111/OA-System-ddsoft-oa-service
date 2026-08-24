package org.flowengine.im.dto;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * Group Member DTO
 *
 * @author 陈伟华
 */
@Data
public class GroupMemberDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** Member ID */
    private String id;

    /** Group ID */
    private String groupId;

    /** User ID */
    private Long userId;

    /** User name */
    private String userName;

    /** User avatar */
    private String avatar;

    /** Nickname */
    private String nickname;

    /** Department ID */
    private Long deptId;

    /** Department name */
    private String deptName;

    /** Role: owner/admin/member */
    private String role;

    /** Join type: invite/join */
    private String joinType;

    /** Join time */
    private LocalDateTime joinTime;

    /** Is in group: 0-no/1-yes */
    private String isInGroup;

    /** Last speak time */
    private LocalDateTime lastSpeakTime;

    /** Speak count */
    private Integer speakCount;

    /** Is muted */
    private Boolean isMuted;
}
