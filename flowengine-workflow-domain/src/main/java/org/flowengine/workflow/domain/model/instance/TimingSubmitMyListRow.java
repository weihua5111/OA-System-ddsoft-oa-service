package org.flowengine.workflow.domain.model.instance;

import java.time.LocalDateTime;

/**
 * 定时提交「我的列表」查询结果的领域读侧投影（AD-002 第七批，TimingSubmitApiService 注入端口化）。
 *
 * <p><b>为什么存在</b>：{@code TimingSubmitMyListMapper#selectMyTimingSubmitList} 返回
 * infrastructure 层的 {@code TimingSubmitMyListPO}（fe_wf_timing_submit 与 fe_wf_inst_info
 * 联表投影），PO 不能漏进 application 的端口签名。应用层调用点只消费
 * instId / title / timingSubmitTime / status / createTime 五个字段，
 * 按最小投影惯例收敛为本 record，由 {@code TimingSubmitMyListRepositoryAdapter}
 * 负责 PO → 本投影的逐字段转换。
 *
 * <p>SQL 口径（联表、删除可见性过滤、ORDER BY create_time DESC、LIMIT/OFFSET）
 * 全部由 Mapper 既有 SQL 承载，本投影不做任何加工。
 *
 * @param instId           流程实例ID（ts.inst_id）
 * @param title            工作名称/标题（i.name），联表未命中时为 null
 * @param timingSubmitTime 定时提交时间（ts.submit_time）
 * @param status           状态：0-待执行 1-已执行 2-已取消
 * @param createTime       创建时间（ts.create_time）
 */
public record TimingSubmitMyListRow(
        String instId,
        String title,
        LocalDateTime timingSubmitTime,
        Integer status,
        LocalDateTime createTime) {
}