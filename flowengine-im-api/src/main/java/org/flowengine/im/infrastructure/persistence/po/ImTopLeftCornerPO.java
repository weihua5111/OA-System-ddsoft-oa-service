package org.flowengine.im.infrastructure.persistence.po;
import lombok.Data;
import java.time.LocalDateTime;

@Data
public class ImTopLeftCornerPO {
    private Long id;
    private Long userId;
    private String appName;
    private String appIcon;
    private String appUrl;
    private Integer displayOrder;
    private Boolean isEnabled;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
