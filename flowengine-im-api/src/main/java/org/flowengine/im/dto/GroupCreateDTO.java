package org.flowengine.im.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;
import lombok.AllArgsConstructor;

import java.io.Serializable;
import java.util.List;

/**
 * Group Create DTO
 *
 * @author 陈伟华
 */
@Data
@AllArgsConstructor
public class GroupCreateDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** Group name */
    @NotBlank(message = "Group name cannot be empty")
    private String groupName;

    /** Group avatar */
    private String avatar;

    /** Group description */
    private String description;

    /** Group type: normal-chat/public-chat */
    private String groupType = "chat";

    /** Department ID */
    private Long deptId;

    /** Department name */
    private String deptName;

    /** Max member count */
    private Integer maxMemberCount = 500;

    /** Join type: 0-allow/1-need-verify/2-forbid-join */
    private String joinType = "1";

    /** Member IDs */
    @NotEmpty(message = "Member IDs cannot be empty")
    private List<Long> memberIds;
}
