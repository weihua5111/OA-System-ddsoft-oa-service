package org.flowengine.im.dto;

import lombok.Data;
import lombok.AllArgsConstructor;

import java.io.Serializable;

/**
 * Group Update DTO
 *
 * @author 陈伟华
 */
@Data
@AllArgsConstructor
public class GroupUpdateDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** Group name */
    private String groupName;

    /** Group avatar */
    private String avatar;

    /** Group description */
    private String description;

    /** Max member count */
    private Integer maxMemberCount;

    /** Join type: 0-allow/1-need-verify/2-forbid-join */
    private String joinType;

    /** Group status: 0-normal/1-closed/2-dissolved */
    private String status;

    /** Is saved: 0-no/1-yes */
    private String isSaved;
}
