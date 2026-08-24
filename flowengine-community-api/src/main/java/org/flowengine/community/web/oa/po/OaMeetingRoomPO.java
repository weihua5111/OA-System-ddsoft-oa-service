package org.flowengine.community.web.oa.po;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * OA会议室 PO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class OaMeetingRoomPO {

    private Long id;
    private String name;
    private String building;
    private String floor;
    private Integer capacity;
    private String device;
    private String status;
    private String description;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
}