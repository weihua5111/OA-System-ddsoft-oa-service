package org.flowengine.admin.application.oa.project.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 首页初始化DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class HomeInitDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 面板数据 */
    private HomePanelDTO panel;

    /** 应用配置列表 */
    private java.util.List<java.util.Map<String, Object>> config;

    /** 应用列表 */
    private java.util.List<AppItemDTO> apps;

    /** 未读数量 */
    private UnreadCountDTO unreadCount;

    /** 流程数量 */
    private FlowNumDTO flowNum;
}
