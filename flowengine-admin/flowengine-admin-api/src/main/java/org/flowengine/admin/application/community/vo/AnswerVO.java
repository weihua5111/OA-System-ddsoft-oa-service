package org.flowengine.admin.application.community.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Map;

/**
 * 问卷答案VO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "问卷答案VO")
public class AnswerVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "答案ID")
    private Long id;

    @Schema(description = "问卷ID")
    private Long questionnaireId;

    @Schema(description = "问卷标题")
    private String questionnaireTitle;

    @Schema(description = "用户ID")
    private Long userId;

    @Schema(description = "用户名")
    private String userName;

    @Schema(description = "用户头像")
    private String userAvatar;

    @Schema(description = "IP地址")
    private String ipAddress;

    @Schema(description = "提交时间")
    private LocalDateTime submitTime;

    @Schema(description = "问题回答Map,key为问题ID,value为用户提交的答案")
    private Map<String, Object> answers;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;
}
