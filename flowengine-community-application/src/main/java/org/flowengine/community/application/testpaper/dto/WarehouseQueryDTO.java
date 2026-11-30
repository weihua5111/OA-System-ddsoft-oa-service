package org.flowengine.community.application.testpaper.dto;

/**
 * 题库查询DTO
 *
 */
public record WarehouseQueryDTO(
        String keyword,
        int pageNo,
        int pageSize
) {
    public WarehouseQueryDTO {
        if (pageNo < 1) pageNo = 1;
        if (pageSize < 1) pageSize = 10;
        if (pageSize > 100) pageSize = 100;
    }

    public int offset() {
        return (pageNo - 1) * pageSize;
    }
}
