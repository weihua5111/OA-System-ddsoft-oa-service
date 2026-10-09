package org.flowengine.reservation.domain.repository;

import org.flowengine.reservation.domain.common.PageResult;
import org.flowengine.reservation.domain.entity.FeRsvKb;

import java.util.List;

/**
 * 知识库仓储。
 * 20261007-chenweihua：领域层只认这个端口，不认 Mapper。
 */
public interface FeRsvKbRepository {

    /**
     * 按主键查（只查未删除）。
     *
     * @param id 知识条目主键
     * @return 条目实体，不存在返回 null
     */
    FeRsvKb selectById(Long id);

    /**
     * 查某故障分类下的知识条目，受理报修时自动带出历史解法用。
     *
     * @param faultCodeId 故障分类主键
     * @param limit最多返回条数
     * @return 条目列表
     */
    List<FeRsvKb> listByFaultCode(Long faultCodeId, int limit);

    /**
     * 分页查知识库。
     *
     * @param pageNum  页码（从 1 开始）
     * @param pageSize 每页条数
     * @param faultCodeId 故障分类，为空则不限
     * @param status     状态，为空则不限
     * @param keyword    标题模糊匹配，为空则不限
     * @return 分页结果，实现需排除 content 大字段——列表页只展示标题与摘要
     */
    PageResult<FeRsvKb> selectPage(int pageNum, int pageSize, Long faultCodeId, String status, String keyword);

    /**
     * 新增条目。
     *
     * @param kb 知识条目
     * @return 条目主键
     */
    Long insert(FeRsvKb kb);

    /**
     * 整行更新条目。
     *
     * @param kb 知识条目，必须带 id
     * @return 影响行数
     */
    int update(FeRsvKb kb);

    /**
     * 条件累加浏览次数。
     *
     * <p>用单条 UPDATE 而非先查后写：浏览计数是高频且无并发意义的写入，
     * 每次读出来再写回会在并发下丢计数，而丢几个浏览量不影响任何业务判断，
     * 却为此付出一次读+ 一次写与并发冲突的代价。
     *
     * @param id 条目主键
     * @return 影响行数
     */
    int increaseViewCount(Long id);

    /**
     * 条件累加「有用」次数。
     *
     * @param id 条目主键
     * @return 影响行数
     */
    int increaseHelpfulCount(Long id);

    /**
     * 逻辑删除条目，带 del_flag='0' 谓词。
     *
     * @param id 条目主键
     * @return 影响行数
     */
    int deleteById(Long id);
}