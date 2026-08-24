package org.flowengine.app.web.domain.bo;

import lombok.Data;

/**
 * 用户配置 BO
 *
 * @author flowengine
 */
@Data
public class SystemUserConfigBo {
    private Long id;
    private Long userId;
    private String configType;
    private String configContent;
}