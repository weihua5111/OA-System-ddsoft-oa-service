package org.flowengine.community.application.testpaper.dto;

/**
 * 试卷查询 DTO
 *
 * @author 陈伟华
 */
public record TestpaperQueryDTO(
    String keyword,
    Integer state,
    Integer pageNo,
    Integer pageSize
) {}
