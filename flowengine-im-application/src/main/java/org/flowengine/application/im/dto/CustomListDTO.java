package org.flowengine.application.im.dto;

import java.time.LocalDateTime;

/**
 * 20260401-陈伟华-新增：自定义列表DTO
 */
public record CustomListDTO(
    String customListId,
    String photo,
    String listName,
    String customListUrl,
    Integer urlType,
    String urlContent,
    String authorityManagement,
    String authorityManagementContent,
    String num,
    String createBy,
    LocalDateTime createTime
) {}
