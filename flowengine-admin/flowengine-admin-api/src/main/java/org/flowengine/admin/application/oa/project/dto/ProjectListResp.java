package org.flowengine.admin.application.oa.project.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 项目列表响应DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class ProjectListResp implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 项目列表 */
    private List<ProjectItemDTO> list;

    /** 总数 */
    private long total;

    /** 页码 */
    private Integer pageNo;

    /** 每页条数 */
    private Integer pageSize;
}
