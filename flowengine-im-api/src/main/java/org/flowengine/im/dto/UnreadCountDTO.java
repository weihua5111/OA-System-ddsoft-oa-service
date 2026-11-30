package org.flowengine.im.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * Unread Count DTO
 *
 */
@Data
public class UnreadCountDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** Session unread count */
    private Integer sessionUnreadCount;

    /** Message unread count */
    private Integer messageUnreadCount;

    /** Total unread count */
    private Integer totalUnreadCount;
}
