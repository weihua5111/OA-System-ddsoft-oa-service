package org.flowengine.community.application.oa.po;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * OA表单模板 PO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class OaFormTemplatePO {

    private Long id;
    private String name;
    private String description;
    private Long categoryId;
    private String content;
    private String status;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
}