package org.flowengine.crm.application.cmd;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 跟进记录新增/修改入参。
 * 20261026-chenweihua：creatorId/creatorName 描述「谁做的跟进」，
 * 留空时由应用层回填当前登录人，让「我的跟进」列表在漏传时仍然正确。
 */
@Data
public class FollowupCmd implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;

    private String bizType;

    private Long bizId;

    private String bizName;

    private String followType;

    private String content;

    private LocalDateTime followTime;

    private LocalDateTime nextFollowupTime;

    private String nextContent;

    /** 附件列表 JSON 文本 [{id, name, url}] */
    private String attachments;

    private Long creatorId;

    private String creatorName;

    private Long deptId;
}
