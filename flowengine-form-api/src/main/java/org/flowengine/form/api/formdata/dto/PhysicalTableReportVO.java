package org.flowengine.form.api.formdata.dto;

import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * 20260723-物理表报表总览
 *
 * @author 陈伟华
 */
@Data
public class PhysicalTableReportVO {

    /** 物理表总数 */
    private Integer totalTables;
    /** 已激活版本数 */
    private Integer activatedTables;
    /** 全部数据条数（含 del_flag = 1） */
    private Long totalRecordsAll;
    /** 有效数据条数（del_flag = 0） */
    private Long totalRecordsActive;
    /** 各数据源迁移成功数（draft / flowable_ru / flowable_hi） */
    private Map<String, Long> migrationBySource;
    /** DDL 总成功 / 失败 */
    private Long ddlSuccessCount;
    private Long ddlFailCount;
    /** 各物理表记录数（formKey → recordCount） */
    private List<TableRecord> tableRecords;

    /**
     * 单表记录数
     */
    @Data
    public static class TableRecord {
        private String formKey;
        private Integer formVersion;
        private String tableName;
        private String tableComment;
        private Long recordCount;
        private Integer activated;
        private Boolean actuallyExists;
    }
}
