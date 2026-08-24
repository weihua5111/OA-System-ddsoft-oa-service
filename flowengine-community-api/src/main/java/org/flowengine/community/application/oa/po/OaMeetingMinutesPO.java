package org.flowengine.community.application.oa.po;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * OA会议纪要 PO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class OaMeetingMinutesPO {

    private Long id;
    private Long meetingId;
    private String content;
    private String attachments;
    private String createBy;
    private LocalDateTime createTime;
}