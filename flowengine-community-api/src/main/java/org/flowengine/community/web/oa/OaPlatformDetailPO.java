package org.flowengine.community.web.oa;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * OA平台详情 PO
 *
 */
@Data
public class OaPlatformDetailPO {

    private Long id;
    private Long platformId;
    private String detailType;
    private String title;
    private String content;
    private Integer sort;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
}
