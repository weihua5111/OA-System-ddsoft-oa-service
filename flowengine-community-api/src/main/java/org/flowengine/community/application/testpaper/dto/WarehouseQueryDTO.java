package org.flowengine.community.application.testpaper.dto;

/**
 * 题库查询 DTO
 *
 * @author 陈伟华
 */
public record WarehouseQueryDTO(
    String keyword,
    Integer pageNo,
    Integer pageSize
) {}
