package org.flowengine.library.domain.model.library.aggregate;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 知识库分类聚合根（DDD 领域模型）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class LibraryCategory implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String id;
    private String parentId;
    private String ancestors;
    private String name;
    private String code;
    private Integer sort;
    private Integer type;
    private String icon;
    private String color;
    private String description;
    private Integer status;
    private String remarks;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private Integer delFlag;
}
