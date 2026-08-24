package org.flowengine.community.domain.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 任务完成历史 DTO（Domain层使用）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class OaTaskFinishDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String id;
    private String taskId;
    private String userId;
    private String userName;
    private String userPhoto;
    private String deptId;
    private String deptName;
    private String positionId;
    private String positionName;
    private LocalDateTime finishTime;
    private String finishContent;
    private String attachments;
    private String status;
    private String createBy;
    private LocalDateTime createTime;
    private String delFlag;
    private String auditContent;
    private String effPoint;
    private String qltyPoint;
    private String totalPoint;
    private String auditUserId;
    private String auditUserName;
    private LocalDateTime auditDate;
    private String updateBy;
    private LocalDateTime updateTime;
    private String remark;
}
