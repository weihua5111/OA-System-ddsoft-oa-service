package org.flowengine.domain.model.oa.menu.vo;

import java.time.LocalDateTime;

/**
 * 菜单访问日志VO（定义在领域层供仓储接口使用）
 *
 * @author ChenWeihua
 */
public record MenuAccessLogVO(
        Long menuId,
        Long userId,
        String userName,
        Long menuTypeId,
        String menuTypeName,
        String menuName,
        String menuPath,
        String accessType,
        String ip,
        String userAgent,
        Boolean accessResult,
        String failReason,
        LocalDateTime createTime
) {
}
