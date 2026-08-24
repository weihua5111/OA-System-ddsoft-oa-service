package org.flowengine.community.application.oa.po;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * OA产品分类 PO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class OaProductCategoryPO {

    private Long id;
    private String name;
    private String description;
    private Integer sort;
    private LocalDateTime createTime;
}
