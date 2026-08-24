package org.flowengine.community.infrastructure.oa.persistence;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * OA任务完成 PO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class OaTaskFinishPO {
    private Long id;
    private Long taskId;
    private Integer isFinish;
    private String content;
    private String locInfos;
    private String lng;
    private String lat;
    private String locTitle;
    private String locDetail;
    private String attachments;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
}