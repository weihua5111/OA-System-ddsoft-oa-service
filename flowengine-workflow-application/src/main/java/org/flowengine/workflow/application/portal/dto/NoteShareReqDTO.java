package org.flowengine.workflow.application.portal.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 笔记分享请求对象。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class NoteShareReqDTO {

    private Long noteId;
    private String shareToUserIds;
    private Integer expireType;
    private String expireTime;
}
