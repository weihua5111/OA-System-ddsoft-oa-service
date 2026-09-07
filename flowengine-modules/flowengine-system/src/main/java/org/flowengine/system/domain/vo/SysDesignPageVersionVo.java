package org.flowengine.system.domain.vo;

import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.system.domain.SysDesignPageVersion;

import java.io.Serial;
import java.util.Date;

/**
 * 设计页面版本 VO
 *
 * @author 陈伟华
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class SysDesignPageVersionVo extends SysDesignPageVersion {

    @Serial
    private static final long serialVersionUID = 1L;

    private String id;

    private String pageId;

    private String pageName;

    private String label;

    private String version;

    private String payload;

    private String source;

    private String data;

    private String snapshot;

    private Long createdAt;

    private Date createTime;
}