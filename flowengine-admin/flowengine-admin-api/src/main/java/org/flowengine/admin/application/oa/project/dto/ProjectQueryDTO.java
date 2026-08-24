package org.flowengine.admin.application.oa.project.dto;

import lombok.Data;

import jakarta.validation.constraints.NotBlank;
import java.io.Serial;
import java.io.Serializable;

/**
 * 项目查询DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class ProjectQueryDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 关键词搜索 */
    private String keyword;

    /** 项目状态 */
    private String status;

    /** 负责人ID */
    private String principal;

    /** 项目类型 */
    private String type;

    /** 页码 */
    private Integer pageNo = 1;

    /** 每页条数 */
    private Integer pageSize = 10;
}
