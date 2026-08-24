package org.flowengine.domain.model.oa.menu.vo;

import java.time.LocalDateTime;

/**
 * 菜单使用对象VO（定义在领域层供仓储接口使用）
 *
 * @author ChenWeihua
 */
public record MenuUseVO(
        String id,
        String name,
        String type,
        LocalDateTime createTime
) {
}
