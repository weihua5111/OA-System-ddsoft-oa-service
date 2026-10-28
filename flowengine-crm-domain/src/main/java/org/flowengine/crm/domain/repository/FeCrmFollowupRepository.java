package org.flowengine.crm.domain.repository;

import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmFollowup;
import org.flowengine.crm.domain.query.FollowupQuery;

import java.util.List;

/**
 * 跟进记录仓储端口。
 * 20261026-chenweihua：领域层只认这个端口，不认 Mapper（规范 §1.1 R1/R2/R3）。
 */
public interface FeCrmFollowupRepository {

    /** 按主键查（只查未删除），不存在返回 null */
    FeCrmFollowup selectById(Long id);

    /** 按主键批量查（只查未删除），保持入参顺序，缺失的跳过 */
    List<FeCrmFollowup> selectByIds(List<Long> ids);

    /** 分页查，可按 Query 过滤（Query 为空则不过滤） */
    PageResult<FeCrmFollowup> selectPage(int pageNum, int pageSize, FollowupQuery query);

    /** 查列表（调用方必须自行限制条数上限） */
    List<FeCrmFollowup> selectList(FollowupQuery query);

    /**
     * 按业务对象查其全部跟进记录（未删除）。
     * 20261026-chenweihua：合并客户时要把源客户的跟进记录迁到目标客户，
     * 这条查询走 idx_crm_followup_biz 索引，是合并路径上唯一的入口。
     *
     * @param bizType 业务对象类型 lead / customer / opportunity / order
     * @param bizId   业务对象主键
     * @return 该业务对象下的跟进记录，空则返回空列表
     */
    List<FeCrmFollowup> selectByBiz(String bizType, Long bizId);

    /** 新增，返回主键 */
    Long insert(FeCrmFollowup entity);

    /** 整行更新，返回影响行数 */
    int update(FeCrmFollowup entity);

    /**
     * 批量更新（MyBatis-Plus BaseMapper.updateById(Collection) 批量重载）。
     * 20261026-chenweihua：批量写必须走 batch 接口，逐条 update 在批量编辑场景会放大成 N 次往返。
     */
    int updateBatch(List<FeCrmFollowup> entities);

    /** 逻辑删除（del_flag 置 '1'），返回影响行数 */
    int deleteById(Long id);
}
