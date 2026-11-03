package org.flowengine.crm.domain.stat;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;

/**
 * 员工档案（BP-05a-2 业绩提成用）。
 *
 * <p>20261031-chenweihua：提成规则里的「第1年内 / 第2年内 / 第3年内及以上」
 * 需要员工的入职时间，这个信息只在员工档案里有 —— 业务单据（订单 / 回款）
 * 上只有「归属人」与「归属人姓名」，没有入职日期。
 *
 * <p>档案里的姓名比业务单据上冗余的 {@code owner_name} 更权威：
 * 单据上的姓名是手填的文本，实际数据里出现过「batchfix-receiver」
 * 这种根本不是人名的值，而档案里存的是「疯狂的狮子Li」「张三」。
 */
@Data
public class CrmEmployeeProfileStat implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 员工 id（雪花 id） */
    private Long ownerId;

    /** 员工姓名 */
    private String ownerName;

    /** 所属部门 id */
    private Long deptId;

    /** 所属部门名称 */
    private String deptName;

    /**
     * 入职基准日期。
     *
     * <p>取值来源与优先级见 {@code entryDateSource}。
     */
    private LocalDate entryDate;

    /**
     * 入职基准日期的来源：
     * <ul>
     *   <li>{@code entry_date} —— 员工档案里填的入职日期；</li>
     *   <li>{@code create_time} —— 入职日期没填，退回账号创建时间；</li>
     *   <li>null —— 两个日期都没有，时间规则用不了。</li>
     * </ul>
     */
    private String entryDateSource;
}
