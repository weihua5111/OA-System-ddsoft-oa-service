package org.flowengine.portal.domain.vo;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 用户面板布局VO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PortalUserLayoutVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String id;
    private Long userId;
    private String layoutName;
    private String layoutType;
    private String layoutConfig;
    private String isDefault;
    private String status;
    private Integer sortNo;
    private String remark;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
