package org.flowengine.application.system.extend.dto;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

/**
 * 部门扩展保存DTO
 *
 * @author ChenWeihua
 */
public record SysDeptExtendSaveDTO(
        @NotNull(message = "部门ID不能为空")
        Long deptId,

        // 编码
        String code,
        String parentCode,
        String organizationCode,

        // 组织属性
        String type,
        String grade,
        Boolean isDang,

        // 联系
        String address,
        String zipCode,
        String master,
        String fax,

        // 收文
        String receiver,

        // 党组织
        String joinReviewType,
        Integer joinReviewDays,
        LocalDateTime joinReviewExpiryDate,

        // 显示
        String copyTitle,

        // 性能
        Boolean hasChildren,
        String childDeptList,
        Integer wechatNumCode
) {
}
