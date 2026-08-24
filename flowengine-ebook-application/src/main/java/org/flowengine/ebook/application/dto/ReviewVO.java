package org.flowengine.ebook.application.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 书评VO
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Data
public class ReviewVO {

    private String id;
    private String bookId;
    private String userId;
    private String userName;
    private Integer rating;
    private String content;
    private Integer likeCount;
    private Boolean anonymous;
    private LocalDateTime createTime;
}