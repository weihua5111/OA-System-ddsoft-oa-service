package org.flowengine.app.web.domain.vo;

import lombok.Data;

/**
 * 用户配置 VO
 *
 * @author flowengine
 */
@Data
public class SystemUserConfigVo {
    private Long id;
    private Long userId;
    private String configType;
    private String configContent;
    private String createTime;
    private String updateTime;
}