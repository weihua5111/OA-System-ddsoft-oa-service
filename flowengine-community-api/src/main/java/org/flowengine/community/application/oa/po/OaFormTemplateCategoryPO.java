package org.flowengine.community.application.oa.po;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * OA表单模板分类 PO
 *
 */
@Data
public class OaFormTemplateCategoryPO {

    private Long id;
    private String name;
    private String description;
    private Integer sort;
    private String createBy;
    private LocalDateTime createTime;
}