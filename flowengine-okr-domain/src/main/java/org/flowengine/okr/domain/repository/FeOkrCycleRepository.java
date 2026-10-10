package org.flowengine.okr.domain.repository;

import org.flowengine.okr.domain.common.PageResult;
import org.flowengine.okr.domain.entity.FeOkrCycle;

import java.util.List;

/**
 * OKR 周期仓储。
 * 20261010-chenweihua：领域层只认这个端口，不认 Mapper（规范 §5.4）。
 */
public interface FeOkrCycleRepository {

    /** 按主键查（只查未删除），不存在返回 null */
    FeOkrCycle selectById(Long id);

    /** 查当前周期（is_current='1'），不存在返回 null */
    FeOkrCycle selectCurrent();

    /** 分页查周期列表，可按状态过滤（status 为空则不限） */
    PageResult<FeOkrCycle> selectPage(int pageNum, int pageSize, String status, String keyword);

    /** 查全部未删除周期，按开始日期倒序 */
    List<FeOkrCycle> selectAll();

    /** 新增，返回主键 */
    Long insert(FeOkrCycle cycle);

    /** 整行更新（乐观锁 version 由 PO 层处理），返回影响行数 */
    int update(FeOkrCycle cycle);

    /** 逻辑删除 */
    int deleteById(Long id);

    /**
     * 将除指定 id 外的所有周期 is_current 置 0。
     * 20261010-chenweihua：当前周期全局唯一是业务约束，靠先查全表再逐条更新会并发写重，
     * 交给一条 UPDATE 语句在库层完成。
     *
     * @param keepId 保留为当前周期的 id
     * @return 影响行数
     */
    int clearCurrentExcept(Long keepId);
}
