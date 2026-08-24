package org.flowengine.library.domain.model.library.aggregate;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 知识库聚合根（DDD 领域模型）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class Library implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String id;
    private String name;
    private String code;
    private String categoryId;
    private String categoryName;
    private String coverImage;
    private String description;
    private Integer sort;
    private Integer status;
    private Long visitCount;
    private Long favoriteCount;
    private Long documentCount;
    private Integer allowComment;
    private Integer allowShare;
    private Integer permissionType;
    private String visibleDepts;
    private String visibleUsers;
    private String tags;
    private String remarks;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private Integer delFlag;
}
