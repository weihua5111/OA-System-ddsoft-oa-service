package org.flowengine.im.infrastructure.persistence.po;
import lombok.Data;
import java.time.LocalDateTime;

@Data
public class ImCustomPO {
    private Long id;
    private Long userId;
    private String customName;
    private Integer sortOrder;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
