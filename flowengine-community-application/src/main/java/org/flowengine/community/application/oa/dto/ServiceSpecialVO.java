package org.flowengine.community.application.oa.dto;

/**
 * 服务专题 VO
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record ServiceSpecialVO(
        Long id,
        String comprehensiveName,
        String comprehensiveColumnId,
        String comprehensiveColumnName,
        String comprehensiveType,
        String comprehensiveTypeName,
        String comprehensiveImage,
        String showRight,
        String headTitle,
        String headColor,
        String headWidth,
        String headHeight,
        String headImage,
        String headContent,
        String headType,
        String headBackgroundType,
        String headGradient,
        String tabType,
        String rightType,
        String backgroundType,
        String gradient,
        String userList,
        String deptList,
        String roleList,
        String createBy,
        String createName,
        String createTime,
        String updateBy,
        String updateTime,
        String router
) {
}
