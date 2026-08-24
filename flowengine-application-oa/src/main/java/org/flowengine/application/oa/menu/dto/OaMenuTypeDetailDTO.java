package org.flowengine.application.oa.menu.dto;

import java.time.LocalDateTime;

/**
 * 菜单类型详情DTO
 *
 * @author ChenWeihua
 */
public record OaMenuTypeDetailDTO(
        Long typeId,
        String typeName,
        String typeCode,
        String icon,
        Boolean isDefault,
        Integer sort,
        String createBy,
        LocalDateTime createTime,
        String updateBy,
        LocalDateTime updateTime,
        String remark
) {
}
