package org.flowengine.admin.application.oa.project.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 20261107-chenweihua-日程协同人引用（前端选人组件返回的最小集）
 *
 * <p>id 是用户 id 字符串（选择器返回 number 也统一转字符串）；name / avatar 是展示快照，
 * 后端按 id 建关联、按 name 落快照列。</p>
 */
@Data
@Schema(description = "日程协同人引用")
public class CalendarCollaboratorRef implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "用户ID")
    private String id;

    @Schema(description = "姓名快照")
    private String name;

    @Schema(description = "头像URL")
    private String avatar;
}
