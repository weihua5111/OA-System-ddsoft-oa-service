package org.flowengine.admin.application.oa.project.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 排名查询DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class RankingQueryDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 排名类型 */
    private String type;

    /** 项目ID */
    private String projectId;

    /** 时间范围 */
    private String dateRange;

    /** 排名数量 */
    private Integer limit = 10;
}
