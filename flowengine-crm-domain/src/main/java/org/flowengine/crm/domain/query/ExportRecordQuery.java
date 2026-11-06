package org.flowengine.crm.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDate;

/**
 * 导出记录查询条件。
 * 20261026-chenweihua：筛选位放在领域层，基础设施层的仓储实现与应用层都要用。
 *
 * <p><b>归属口径落在 creator_id 上</b>：导出记录表没有 owner_id 列，「这份导出是谁发起的」
 * 记在 creator_id（且有索引），所以数据范围用 {@link #scope} + {@link #creatorId} 表达，
 * 不再留一个谁都不读的 ownerId 空位。
 *
 * <p><b>日期区间落在创建时间上</b>：export_time 是导出任务回填的，异步导出在跑完之前是空的，
 * 按导出时间筛会把「还在处理中」的记录整批筛掉，用户看到的是「导出记录不见了」。
 */
@Data
@Accessors(chain = true)
public class ExportRecordQuery {

    /** 关键字：匹配文件名 */
    private String keyword;

    /** 数据范围：mine / subordinate / collaborated / all（契约 §2.2），不传按 mine */
    private String scope;

    /** 归属部门 */
    private Long deptId;

    /** 创建时间起（含） */
    private LocalDate dateStart;

    /** 创建时间止（含） */
    private LocalDate dateEnd;

    /** 导出模块 */
    private String module;

    /** 处理状态：processing / success / failed */
    private String status;

    /** 导出人 id（导出记录表用 creator_id 记导出人，且该列有索引） */
    private Long creatorId;
}
