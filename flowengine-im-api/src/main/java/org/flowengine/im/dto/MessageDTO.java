package org.flowengine.im.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.Builder;

import java.io.Serializable;

/**
 * Message DTO (for IM API layer)
 *
 * @author 陈伟华
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MessageDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String id;
    private String msgId;
    private String fromUserId;
    private String toUserId;
    private String sessionId;
    private String type;
    private String content;
    private String contentType;
    private Long timestamp;
    private Integer sourceType;
    private Integer status;
    private Integer isRead;
    private String isWithdrawn;
    private String fromUsername;
    private String toUsername;
    private boolean mine;
    private Object createTime;
    private String quoteId;
    private String quoteContent;
}
