package org.flowengine.crm.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDate;

/**
 * 导入记录查询条件。
 * 20261026-chenweihua：筛选位放在领域层，基础设施层的仓储实现与应用层都要用。
 *
 * <p><b>ownerId 保留但不参与过滤</b>：导入记录里存的是 creator_id 没有 owner_id，
 * 拿 ownerId 去筛会落到一个不存在的列上；按人筛请用 creatorId。
 *
 * <p><b>日期区间落在创建时间上</b>：import_time 是导入任务回填的，异步导入在跑完之前是空的，
 * 按导入时间筛会把「还在处理中」的记录整批筛掉，用户看到的是「导入记录不见了」。
 */
@Data
@Accessors(chain = true)
public class ImportRecordQuery {

    /** 关键字：匹配文件名 */
    private String keyword;

    /** 归属人；导入记录表没有 owner_id 列，此字段保留只为与全模块 Query 形状一致，不参与过滤 */
    private Long ownerId;

    /** 归属部门 */
    private Long deptId;

    /** 创建时间起（含） */
    private LocalDate dateStart;

    /** 创建时间止（含） */
    private LocalDate dateEnd;

    /** 导入模块 */
    private String module;

    /** 处理状态：processing / success / failed */
    private String status;

    /** 导入人 id（导入记录表用 creator_id 记导入人，且该列有索引） */
    private Long creatorId;
}
