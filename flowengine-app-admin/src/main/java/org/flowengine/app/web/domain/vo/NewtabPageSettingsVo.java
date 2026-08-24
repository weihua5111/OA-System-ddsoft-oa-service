package org.flowengine.app.web.domain.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import java.io.Serializable;
import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * 页面设置配置视图对象
 */
@Data
@Schema(description = "页面设置配置视图对象")
public class NewtabPageSettingsVo implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String name;
    private String configKey;
    private List<Long> effectiveUser;
    private List<Long> effectiveDept;
    private List<Long> effectiveRole;
    private Integer enabled;
    private Integer isDefault;

    private Map<String, Object> appGridConfig;
    private Map<String, Object> dockConfig;
    private Map<String, Object> sidebarConfig;
    private Map<String, Object> topbarLeftConfig;
    private Map<String, Object> topbarRightConfig;
    private Map<String, Object> folderConfig;
    private Map<String, Object> backgroundConfig;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date createTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date updateTime;

    private Long createUser;
    private String createUserName;
    private String remark;
}
