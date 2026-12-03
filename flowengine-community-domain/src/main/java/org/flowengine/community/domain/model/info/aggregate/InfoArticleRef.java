package org.flowengine.community.domain.model.info.aggregate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 文章引用（回复链路所需的最小字段集合）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InfoArticleRef {

    private Long id;

    /** 文章作者ID */
    private String userId;

    /** 评论开关：0开 1关 */
    private String commentSwitch;
}
