package org.flowengine.admin.application.oa.project.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 快捷应用DTO
 * 与前端 home.ts QuickApp 接口对齐
 *
 */
@Data
public class QuickAppDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String id;
    private String name;
    private String icon;
    private String url;
    private Integer order;
}
