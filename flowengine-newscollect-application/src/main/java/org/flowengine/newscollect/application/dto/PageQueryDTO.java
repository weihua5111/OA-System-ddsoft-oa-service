package org.flowengine.newscollect.application.dto;

/**
 * DTO for page query
 */
public record PageQueryDTO(
    Integer pageNum,
    Integer pageSize,
    String keyword,
    String columnDictId
) {
    public PageQueryDTO {
        if (pageNum == null || pageNum < 1) pageNum = 1;
        if (pageSize == null || pageSize < 1) pageSize = 10;
        if (pageSize > 100) pageSize = 100;
    }

    public static PageQueryDTO of(Integer pageNum, Integer pageSize) {
        return new PageQueryDTO(pageNum, pageSize, null, null);
    }

    public static PageQueryDTO of(Integer pageNum, Integer pageSize, String keyword) {
        return new PageQueryDTO(pageNum, pageSize, keyword, null);
    }
}
