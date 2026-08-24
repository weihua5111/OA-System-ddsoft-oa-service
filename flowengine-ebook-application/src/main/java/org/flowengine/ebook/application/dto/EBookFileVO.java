package org.flowengine.ebook.application.dto;

import lombok.Data;

/**
 * 电子书文件VO
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Data
public class EBookFileVO {

    private String id;
    private String fileName;
    private String filePath;
    private Long fileSize;
    private String fileType;
    private Integer sortOrder;
}