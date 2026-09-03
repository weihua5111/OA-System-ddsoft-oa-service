package org.flowengine.web.service.dto;

import lombok.Data;
import java.util.List;

/**
 * 通知信息 DTO
 *
 * @author 陈伟华 Team
 */
@Data
public class NoticeInfoDTO {
    /** 通知总数 */
    private Long total;
    /** 未读数 */
    private Long unreadCount;
    /** 通知列表 */
    private List<Object> noticeList;
    /** 公告列表 */
    private List<Object> announcementList;
}
