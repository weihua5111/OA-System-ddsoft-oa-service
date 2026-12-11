package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.instance.TimingSubmitMyListRow;

import java.util.List;

/**
 * 定时提交「我的列表」查询仓储接口（domain 端口）。
 *
 * <p>AD-002 第七批（TimingSubmitApiService 注入端口化）新增：把应用服务对
 * infrastructure {@code TimingSubmitMyListMapper} 的依赖收敛为领域语义。
 * 按绞杀者范式<b>只放当前真正被调用的方法</b>。
 *
 * <p><b>与 {@link InstTimingSubmitRepository} 刻意分立</b>：本端口是
 * fe_wf_timing_submit 与 fe_wf_inst_info 的联表分页投影（含删除可见性过滤），
 * 后者是 fe_wf_timing_submit 单表读写，SQL 口径不可互换。
 */
public interface TimingSubmitMyListRepository {

    /**
     * 查询当前用户的定时提交列表（分页）。
     *
     * <p>口径逐字沿用 {@code TimingSubmitMyListMapper#selectMyTimingSubmitList}：
     * LEFT JOIN inst_info、ts.del_flag 正常、i.delete_status 正常（联表未命中放行）、
     * ORDER BY ts.create_time DESC、LIMIT/OFFSET 三参原样转交。
     *
     * @param userId 提交人ID（ts.submit_user）
     * @param limit  条数上限（Mapper 参数名 limit）
     * @param offset 偏移量（Mapper 参数名 offset）
     * @return 列表投影；Mapper 返回 null 时原样返回 null（薄委托，不做兜底替换）
     */
    List<TimingSubmitMyListRow> listMyTimingSubmit(String userId, int limit, int offset);

    /**
     * 统计当前用户的定时提交数量。
     *
     * <p>口径逐字沿用 {@code TimingSubmitMyListMapper#countMyTimingSubmitList}，
     * 与列表查询同一套 WHERE 条件，返回值原样透传。
     *
     * @param userId 提交人ID
     * @return 记录数
     */
    long countMyTimingSubmit(String userId);
}