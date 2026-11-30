package org.flowengine.application.oa.menu.vo;

import java.time.LocalDateTime;

/**
 * 菜单使用对象VO
 *
 */
public record OaMenuUseVO(
        String id,
        String name,
        String type,
        LocalDateTime createTime
) {
}