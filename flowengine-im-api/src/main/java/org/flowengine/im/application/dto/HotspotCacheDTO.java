package org.flowengine.im.application.dto;
import lombok.Data;
import lombok.AllArgsConstructor;
import java.io.Serializable;

@Data
@AllArgsConstructor
public class HotspotCacheDTO implements Serializable {
    private String hotspotId;
    private String cacheKey;
    private String cacheValue;
    private String cacheType;
    private Long hitCount;
    private Long lastAccessTime;
    private Long expireTime;
}
