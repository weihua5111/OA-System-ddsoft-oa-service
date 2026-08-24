package org.flowengine.adapter.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 通知列表 DTO
 *
 * @author 陈伟华
 * @date 2026-04-09
 */
@Data
@Schema(description = "通知列表响应")
public class NotificationListDTO {

    @Schema(description = "通知列表")
    private List<NotificationDTO> notifications;

    @Schema(description = "总数")
    private Long total;

    public NotificationListDTO(List<NotificationDTO> notifications, Long total) {
        this.notifications = notifications;
        this.total = total;
    }
}