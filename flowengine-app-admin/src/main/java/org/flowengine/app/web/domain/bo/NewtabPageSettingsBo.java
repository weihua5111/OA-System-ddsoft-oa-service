package org.flowengine.app.web.domain.bo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.domain.BaseEntity;
import java.util.List;
import java.util.Map;

/**
 * 页面设置配置业务对象
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "页面设置配置业务对象")
public class NewtabPageSettingsBo extends BaseEntity {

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

    private String remark;
    private Integer pageNum;
    private Integer pageSize;
}
