package org.flowengine.ebook.application.dto;

import lombok.Data;

/**
 * 电子书查询DTO
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Data
public class EBookQueryDTO {

    private Integer pageNum = 1;
    private Integer pageSize = 10;
    private String title;
    private String categoryId;
    private String columnId;
    private String publicFlag;
}