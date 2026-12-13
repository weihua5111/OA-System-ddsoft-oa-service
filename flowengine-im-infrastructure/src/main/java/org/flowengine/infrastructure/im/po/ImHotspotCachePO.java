package org.flowengine.infrastructure.im.po;
import lombok.Data;
import org.flowengine.im.domain.model.row.ImHotspotCache;

import java.time.LocalDateTime;

/**
 * 第二十三波 im9e 批次3 收口：实现 domain 行结构契约 {@link ImHotspotCache}，
 * 字段与 MyBatis 映射零改动，接口方法由 Lombok 生成的读写口天然满足。
 */
@Data
public class ImHotspotCachePO implements ImHotspotCache {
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
