package org.flowengine.admin.application.oa.project.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 应用项DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class AppItemDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 应用ID */
    private String id;

    /** 应用名称 */
    private String name;

    /** 应用图标 */
    private String icon;

    /** 应用URL */
    private String url;

    /** 应用描述 */
    private String description;

    /** 排序 */
    private Integer sort;
}
