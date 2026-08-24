package org.flowengine.community.application.testpaper.dto;

/**
 * 试卷查询DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record TestpaperQueryDTO(
        String keyword,
        Integer state,
        int pageNo,
        int pageSize
) {
    public TestpaperQueryDTO {
        if (pageNo < 1) pageNo = 1;
        if (pageSize < 1) pageSize = 10;
        if (pageSize > 100) pageSize = 100;
    }

    public int offset() {
        return (pageNo - 1) * pageSize;
    }
}
