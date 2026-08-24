package org.flowengine.community.domain.model.community.aggregate;

import lombok.Getter;
import lombok.Setter;

import java.io.Serial;
import java.io.Serializable;

/**
 * 社区小组描述聚合根
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Getter
@Setter
public class CommunityGroupDescription implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;
    private Long groupId;
    private String description;
    private String descriptionHandler;
    private String tenantCode;
    private String createBy;
    private java.time.LocalDateTime createTime;
    private String updateBy;
    private java.time.LocalDateTime updateTime;
    private String delFlag;
}