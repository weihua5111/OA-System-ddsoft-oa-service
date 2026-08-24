package org.flowengine.community.web.oa;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * OA服务详情 PO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class OaServiceDetailPO {

    private Long id;
    private Long serviceId;
    private String detailType;
    private String title;
    private String content;
    private Integer sort;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
}
