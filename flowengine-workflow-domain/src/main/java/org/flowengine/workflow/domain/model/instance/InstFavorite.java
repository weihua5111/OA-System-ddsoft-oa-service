package org.flowengine.workflow.domain.model.instance;

import lombok.Data;
import lombok.Builder;
import java.time.LocalDateTime;

/**
 * 流程实例收藏领域模型
 * 
 * 开发时间：2026-09-04
 * 职责：表示用户收藏的具体流程实例
 */
@Data
@Builder
public class InstFavorite {

    private Long id;
    private String userId;
    private String instId;
    private LocalDateTime createTime;

    public boolean isFavorite() {
        return id != null;
    }
}
