package org.flowengine.application.im.dto;

import java.time.LocalDateTime;

/**
 * 20260401-陈伟华-新增：角标定制DTO
 */
public record TopLeftCornerDTO(
    String leftCornerId,
    String photo,
    String leftCornerPosition,
    String overallArrangement,
    String leftCornerUrl,
    Integer urlType,
    String urlContent,
    String authorityManagement,
    String authorityManagementContent,
    String num,
    String createBy,
    LocalDateTime createTime
) {}
