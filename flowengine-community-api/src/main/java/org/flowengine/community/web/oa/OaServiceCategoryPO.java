package org.flowengine.community.web.oa;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * OA服务分类 PO
 *
 */
@Data
public class OaServiceCategoryPO {

    private Long id;
    private String name;
    private String code;
    private String parentId;
    private String level;
    private Integer sort;
    private String icon;
    private String color;
    private String memo;
    private Integer status;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
}
