package org.flowengine.community.application.oa.po;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * OA专题专栏 PO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class OaSpecialColumnPO {

    private Long id;
    private String name;
    private String description;
    private String coverUrl;
    private Integer sort;
    private Integer status;
    private LocalDateTime createTime;
}
