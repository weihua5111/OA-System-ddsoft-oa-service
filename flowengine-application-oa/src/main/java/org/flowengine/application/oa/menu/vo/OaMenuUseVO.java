package org.flowengine.application.oa.menu.vo;

import java.time.LocalDateTime;

/**
 * 菜单使用对象VO
 *
 * @author ChenWeihua
 */
public record OaMenuUseVO(
        String id,
        String name,
        String type,
        LocalDateTime createTime
) {
}