package org.flowengine.im.domain.model.entity;
import lombok.Data;
import java.time.LocalDateTime;

@Data
public class ImGroup {
    private Long id;
    private String groupId;
    private String groupName;
    private String avatar;
    private Long ownerId;
    private Integer memberCount;
    private String type;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
