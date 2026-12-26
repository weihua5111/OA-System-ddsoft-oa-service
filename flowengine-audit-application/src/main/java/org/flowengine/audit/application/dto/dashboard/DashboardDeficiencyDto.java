package org.flowengine.audit.application.dto.dashboard;

import lombok.Data;
import org.flowengine.audit.application.dto.NameValue;

import java.util.List;

/**
 * 缺陷分布：按等级 / 来源 / 单位 / 状态分组，加总体整改率与超期数。
 * 说明：audit_deficiency 无独立「类型」列，类型维度以来源（source）分布呈现。
 */
@Data
public class DashboardDeficiencyDto {

    /** 缺陷总数（与 overview.deficiency.totalDeficiencies 一致） */
    private long total;

    /** 重大缺陷（MAJOR） */
    private long major;

    /** 重要缺陷（IMPORTANT） */
    private long important;

    /** 一般缺陷（GENERAL） */
    private long general;

    /** 已关闭（CLOSED） */
    private long closed;

    /** 整改率 = 已关闭 / 总数（%） */
    private double rectifyRate;

    /** 超期缺陷数（is_overdue=1） */
    private long overdue;

    /** 按等级分布 */
    private List<NameValue> byLevel;

    /** 按来源分布（TEST/CSA/EXTERNAL/MANUAL） */
    private List<NameValue> bySource;

    /** 按单位（org_name）分布 */
    private List<NameValue> byOrg;

    /** 按状态分布 */
    private List<NameValue> byStatus;
}
