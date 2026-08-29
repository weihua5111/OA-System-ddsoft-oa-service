package org.flowengine.common.system.domain.vo;

import lombok.Data;
import java.io.Serializable;

@Data
public class SysDesignPageVersionVo implements Serializable {
    private Long versionId;
    private Long pageId;
    private Integer version;
    private String pageData;
    private String comment;
    private String status;
}
