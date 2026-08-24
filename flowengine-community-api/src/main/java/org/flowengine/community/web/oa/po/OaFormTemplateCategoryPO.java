package org.flowengine.community.web.oa.po;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * OA表单模板分类 PO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class OaFormTemplateCategoryPO {

    private Long id;
    private String name;
    private String description;
    private Integer sort;
    private String status;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
}