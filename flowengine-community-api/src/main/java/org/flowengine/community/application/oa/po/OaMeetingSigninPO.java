package org.flowengine.community.application.oa.po;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * OA会议签到 PO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class OaMeetingSigninPO {

    private Long id;
    private Long meetingId;
    private String userId;
    private String userName;
    private LocalDateTime signinTime;
    private String location;
    private String remark;
}