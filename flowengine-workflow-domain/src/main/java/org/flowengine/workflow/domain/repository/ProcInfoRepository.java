package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.definition.ProcInfo;

import java.util.List;

/**
 * 流程定义信息仓储接口（DDD 端口）
 * <p>
 * 封装 fe_wf_proc_info 表的持久化操作，
 * 应用层通过此接口完成部署、级联删除和恢复，不直接依赖 Mapper/PO。
 *
 * @author 陈伟华
 * @date 2026-09-04
 * @update 20261013-A0-2 新增 searchByKeyword：把原 GlobalSearchApplicationService 里的
 *         LambdaQueryWrapper 条件收进 infrastructure，application 层不再出现 MP 的 Wrapper 类型
 */
public interface ProcInfoRepository {

    /**
     * 插入一条流程定义记录
     *
     * @param procInfo 流程定义领域模型
     * @return 受影响行数
     */
    int insert(ProcInfo procInfo);

    /**
     * 清除指定 modelKey 下所有版本的 latest 标志（置 0）
     *
     * @param modelKey 流程模型键
     * @return 受影响行数
     */
    int clearLatest(String modelKey);

    /**
     * 按模型键软删除所有版本（del_flag = 1）
     *
     * @param modelKey 流程模型键
     * @return 受影响行数
     */
    int logicDeleteByModelKey(String modelKey);

    /**
     * 按模型键恢复软删除的记录（del_flag = 0）
     *
     * @param modelKey 流程模型键
     * @return 受影响行数
     */
    int restoreByModelKey(String modelKey);

    /**
     * 按模型键物理删除所有版本的记录
     *
     * @param modelKey 流程模型键
     * @return 受影响行数
     */
    int deleteByModelKey(String modelKey);

    /**
     * 按关键词模糊搜索流程定义（全局搜索用）
     * <p>
     * 20261013-A0-2：等价替换原 application 层的 Wrapper 条件——
     * {@code del_flag = 0 AND (name LIKE ? OR proc_key LIKE ?)}，按 {@code id DESC} 排序，取前 limit 条。
     * 具体 SQL 口径由 infrastructure 侧实现，端口只描述"要什么"。
     *
     * @param keyword 搜索关键词（已 trim，不做模糊符包装）
     * @param limit   返回条数上限
     * @return 命中的流程定义列表
     */
    List<ProcInfo> searchByKeyword(String keyword, int limit);

    /**
     * 查询所有未删除的流程定义（按 id 倒序）。
     * <p>
     * 20261014-A0-2 第 6 批：等价替换原 ProcessCategoryTreeService 里的
     * {@code procInfoMapper.selectAllActive()} 直连——自定义 SQL 原样转发
     * （{@code WHERE del_flag = 0 ORDER BY id DESC}），端口不追加任何额外过滤。
     *
     * @return 流程定义列表，未命中时返回空列表
     */
    List<ProcInfo> findAllActive();
}
