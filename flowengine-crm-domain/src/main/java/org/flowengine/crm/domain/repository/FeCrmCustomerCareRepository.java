package org.flowengine.crm.domain.repository;

import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmCustomerCare;
import org.flowengine.crm.domain.query.CustomerCareQuery;

import java.util.List;

/**
 * 客户关怀仓储端口。
 * 20261026-chenweihua：领域层只认这个端口，不认持久化实现（规范 R1/R2/R4）。
 * 实现落在基础设施侧，用 MyBatis-Plus 的条件构造器查询，零 XML、零裸 SQL。
 *
 * <p>状态筛选里带「过期」这一虚拟状态：过期按生日在查询期算出，不落库，
 * 仓储实现负责把「查已过期」翻译成「未处理且生日落在本月且已过生日」这组条件。
 */
public interface FeCrmCustomerCareRepository {

    /** 按主键查（只查未删除），不存在返回 null */
    FeCrmCustomerCare selectById(Long id);

    /** 按主键批量查（只查未删除），保持入参顺序，缺失的跳过 */
    List<FeCrmCustomerCare> selectByIds(List<Long> ids);

    /** 分页查，可按查询条件过滤（条件为 null 则不过滤） */
    PageResult<FeCrmCustomerCare> selectPage(int pageNum, int pageSize, CustomerCareQuery query);

    /** 查列表（调用方必须自行限制条数上限） */
    List<FeCrmCustomerCare> selectList(CustomerCareQuery query);

    /** 新增，返回主键 */
    Long insert(FeCrmCustomerCare entity);

    /** 整行更新，返回影响行数 */
    int update(FeCrmCustomerCare entity);

    /**
     * 批量更新。
     * 20261026-chenweihua：批量写必须走 batch 接口，逐条 update 在批量编辑场景会放大成 N 次往返。
     */
    int updateBatch(List<FeCrmCustomerCare> entities);

    /** 逻辑删除（del_flag 置 '1'），返回影响行数 */
    int deleteById(Long id);
}
