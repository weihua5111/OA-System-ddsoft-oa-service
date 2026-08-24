package org.flowengine.application.im.dto;

import lombok.Data;
import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 关注 DTO
 */
@Data
public class AttentionDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String id;

    private String fromId;

    private String toUserId;

    private String status;

    private LocalDateTime createDate;

    private boolean show;
}
