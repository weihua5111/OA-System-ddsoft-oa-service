package org.flowengine.admin.application.community.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;
import java.util.Map;

/**
 * 问卷答案提交DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "问卷答案提交DTO")
public class AnswerSubmitDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "IP地址")
    private String ipAddress;

    @Schema(description = "问题回答Map,key为问题ID,value为用户提交的答案")
    @NotEmpty(message = "问题回答不能为空")
    private Map<String, Object> answers;
}
