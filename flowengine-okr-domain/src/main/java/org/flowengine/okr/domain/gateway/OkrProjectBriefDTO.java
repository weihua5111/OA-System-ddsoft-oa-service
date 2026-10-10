package org.flowengine.okr.domain.gateway;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 项目简要信息（跨域只读投影）。
 * 20261010-chenweihua：OKR 侧对项目域的只读视图。
 *
 * <p>依据方案 v3.1 §1.2 P3 决策：OKR 通过网关<b>只读直连表</b> fe_oa_project，
 * 不经任何项目 Controller（绕开 /oa/project 空壳与 /fe/oa-c/project 社区域的路径争议）。
 *
 * <p>id 用 Long(bigint) 对齐 fe_oa_project.id 实际类型；网关内部若拿到 String 形式的 id，
 * 由其自行转换，<b>不把类型差异泄漏到 OKR 侧</b>。
 */
@Data
public class OkrProjectBriefDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long projectId;

    private String projectNo;

    private String projectName;

    /** 项目进度 0-100，只读展示，绝不参与 KR 评分 */
    private Integer progress;

    private String status;

    private String statusLabel;

    private Long managerId;

    private LocalDate startDate;

    private LocalDate endDate;

    private BigDecimal budget;
}
