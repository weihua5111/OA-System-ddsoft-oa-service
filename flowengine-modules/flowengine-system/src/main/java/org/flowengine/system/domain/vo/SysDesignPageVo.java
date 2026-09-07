package org.flowengine.system.domain.vo;

import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.system.domain.SysDesignPage;

import java.io.Serial;
import java.util.Date;

/**
 * 设计页面 VO
 *
 * @author 陈伟华
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class SysDesignPageVo extends SysDesignPage {

    @Serial
    private static final long serialVersionUID = 1L;

    private String id;

    private String name;

    private String description;

    private Long userId;

    private String userName;

    private String workspaceId;

    private String data;

    private String preview;

    private String category;

    private String extraJson;

    private Integer sort;

    private String status;

    private Integer width;

    private Integer height;

    private java.math.BigDecimal zoom;

    private Integer clip;

    private String objects;

    private String backgroundImage;

    private String parentId;

    private Date createTime;

    private Date updateTime;
}