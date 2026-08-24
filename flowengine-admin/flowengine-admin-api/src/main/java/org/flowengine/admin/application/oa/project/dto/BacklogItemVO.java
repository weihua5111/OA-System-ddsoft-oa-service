package org.flowengine.admin.application.oa.project.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 前端待办项VO
 * 与前端 home.ts BacklogItem 接口对齐
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class BacklogItemVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String id;
    private String title;
    private String description;
    private String priority;
    private String status;
    private String dueTime;
    private String createdAt;
}
