package org.flowengine.application.oa.milestone.dto;

import lombok.Data;
import java.io.Serializable;

/**
 * 里程碑详情参与人DTO
 */
@Data
public class MilestoneDetailMemberDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String id;
    private String userId;
    private String userName;
    private String userImage;
    private String deptId;
    private String deptName;
    private Integer type;
}
