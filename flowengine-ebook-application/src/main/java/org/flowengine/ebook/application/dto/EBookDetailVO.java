package org.flowengine.ebook.application.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 电子书详情VO
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Data
public class EBookDetailVO {

    private String id;
    private String title;
    private String subTitle;
    private String coverPath;
    private String moduleId;
    private String columnId;
    private String categoryId;
    private String description;
    private String url;
    private Integer readCount;
    private String publicFlag;
    private LocalDateTime createTime;
    private String createBy;
    private List<EBookFileVO> files;
    private Double averageRating;
    private Long reviewCount;
}