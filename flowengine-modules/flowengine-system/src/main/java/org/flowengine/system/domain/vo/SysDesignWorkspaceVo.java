package org.flowengine.system.domain.vo;

import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.system.domain.SysDesignWorkspace;

import java.io.Serial;
import java.util.Date;

/**
 * 设计工作空间 VO
 *
 * @author 陈伟华
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class SysDesignWorkspaceVo extends SysDesignWorkspace {

    @Serial
    private static final long serialVersionUID = 1L;

    private String id;

    private String name;

    private String description;

    private Long userId;

    private String userName;

    private String settings;

    private String globalSettings;

    private String userPreferences;

    private String extraJson;

    private Date createTime;

    private Date updateTime;
}