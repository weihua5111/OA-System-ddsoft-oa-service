package org.flowengine.form.api.formdata.dto;

import lombok.Data;

/**
 * 20260723-迁移状态 VO
 * @author 陈伟华
 */
@Data
public class MigrationStatusVO {
    /** 物理表总数 */
    private Integer totalPhysicalTables;
    /** 已迁草稿数 */
    private Integer migratedDrafts;
    /** 已迁 Flowable RU 变量数 */
    private Integer migratedRuVars;
    /** 已迁 Flowable HI 变量数 */
    private Integer migratedHiVars;
    /** 迁移失败数 */
    private Integer failedCount;
    /** 迁移日志条数 */
    private Integer totalMigrationLogs;
    /** 最近迁移时间 */
    private String latestMigrationTime;
}