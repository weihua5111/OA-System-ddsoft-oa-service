package org.flowengine.infrastructure.im.po;
import lombok.Data;
import java.time.LocalDateTime;

@Data
public class ImHotspotCachePO {
    private Long id;
    private String hotspotId;
    private String cacheKey;
    private String cacheValue;
    private String cacheType;
    private Long hitCount;
    private LocalDateTime lastAccessTime;
    private LocalDateTime expireTime;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private String createBy;
    private String updateBy;

    public String getKeyword() {
        return cacheKey;
    }

    public String getHotContent() {
        return cacheValue;
    }
}
