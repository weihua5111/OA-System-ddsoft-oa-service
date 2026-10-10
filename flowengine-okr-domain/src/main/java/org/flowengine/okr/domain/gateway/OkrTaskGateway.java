package org.flowengine.okr.domain.gateway;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 任务域网关（跨域唯一通道）。
 * 20261010-chenweihua：方案 §5.2 —— OKR 绝不注入 CollabTaskMapper，
 * 一切任务读写经本端口。理由（规范 §5.4）：
 * ①任务域是草稿版会变；②仓库已有 3 套任务实现的前车之鉴；③跨域收敛为显式契约。
 *
 * <p><b>实现落在 infrastructure</b>（integration 包），领域/应用层只依赖本接口。
 */
public interface OkrTaskGateway {

    /**
     * 批量查任务简要信息。
     * 20261010-chenweihua：返回值以 taskId 为键，缺失的任务直接不出现在 Map 里——
     * 返回带 null 值的 entry 会让调用方每次取值都要判 null，而任务被删是常态。
     *
     * @param taskIds 任务主键集合
     * @return taskId → 任务简要信息
     */
    Map<Long, OkrTaskBriefDTO> mapTaskBriefs(Collection<Long> taskIds);

    /**
     * 批量建任务（一键拆解）。
     *
     * @param cmds 建任务命令列表
     * @return 命令下标 → 新建任务 id
     */
    Map<Integer, Long> createTasksBatch(List<OkrTaskCreateCmd> cmds);

    /**
     * 解绑任务。
     * 20261010-chenweihua：方案 §5.2 签名。返回影响行数，0 表示本就不存在该关联。
     *
     * @param keyResultId KR 主键
     * @param taskId      任务主键
     * @return 影响行数
     */
    int unlink(Long keyResultId, Long taskId);
}
