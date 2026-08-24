package org.flowengine.admin.application.oa.project.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 排名项DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class RankingItemDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 排名 */
    private Integer rank;

    /** 用户ID */
    private Long userId;

    /** 用户名称 */
    private String userName;

    /** 用户头像 */
    private String userPhoto;

    /** 部门名称 */
    private String deptName;

    /** 任务完成数 */
    private Integer taskCompletedCount;

    /** 项目完成数 */
    private Integer projectCompletedCount;

    /** 逾期任务数 */
    private Integer overdueTaskCount;

    /** 评分 */
    private Double score;

    /** 变化(相比上一周期) */
    private Integer change;
}
