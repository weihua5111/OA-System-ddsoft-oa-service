package org.flowengine.im.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.AllArgsConstructor;

import java.io.Serializable;

/**
 * Session Create DTO
 *
 * @author 陈伟华
 */
@Data
@AllArgsConstructor
public class SessionCreateDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** Session type: single/group */
    @NotBlank(message = "Session type cannot be empty")
    private String sessionType;

    /** Target user ID (for single chat) */
    private Long targetUserId;

    /** Group ID (for group chat) */
    private String groupId;

    /** Session name */
    private String sessionName;

    /** Session avatar */
    private String avatar;
}
