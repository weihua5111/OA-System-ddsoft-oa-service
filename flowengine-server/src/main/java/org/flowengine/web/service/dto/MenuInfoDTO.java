package org.flowengine.web.service.dto;

import lombok.Data;
import java.util.List;

/**
 * 菜单信息 DTO
 *
 * @author 陈伟华 Team
 */
@Data
public class MenuInfoDTO {
    /** 菜单树 */
    private List<Object> menuTree;
    /** 权限标识列表 */
    private List<String> permissions;
    /** 按钮权限列表 */
    private List<String> buttons;
}
