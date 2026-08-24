package org.flowengine.domain.model.form.entity;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * 20260328-陈伟华-表单关注表
 * 用于记录用户关注的表单
 */
@Data
public class FormFollow {

    /** 主键ID */
    private Long id;

    /** 表单ID */
    private Integer formId;

    /** 用户ID */
    private String userId;

    /** 创建时间 */
    private LocalDateTime createTime;
}
