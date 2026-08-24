package org.flowengine.application.system.extend.dto;

import java.time.LocalDateTime;

/**
 * 部门扩展详情DTO
 *
 * @author ChenWeihua
 */
public record SysDeptExtendDetailDTO(
        Long extendId,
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
        Integer wechatNumCode,

        // 审计
        String createBy,
        LocalDateTime createTime,
        String updateBy,
        LocalDateTime updateTime
) {
}
