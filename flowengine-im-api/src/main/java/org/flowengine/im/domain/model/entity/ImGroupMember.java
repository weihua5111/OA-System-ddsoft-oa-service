package org.flowengine.im.domain.model.entity;
import lombok.Data;
import java.time.LocalDateTime;

@Data
public class ImGroupMember {
    private Long id;
    private String groupId;
    private Long userId;
    private String nickname;
    private String role;
    private Boolean isMuted;
    private LocalDateTime joinTime;
}
