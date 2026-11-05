package org.flowengine.crm.domain.repository;

import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmCustomer;
import org.flowengine.crm.domain.query.CustomerQuery;

import java.util.List;

/**
 * 客户仓储端口。
 * 20261026-chenweihua：领域层只认这个端口，不认 Mapper（规范 §1.1 R1/R2/R3）。
 */
public interface FeCrmCustomerRepository {

    /** 按主键查（只查未删除），不存在返回 null */
    FeCrmCustomer selectById(Long id);

    /** 按主键批量查（只查未删除），保持入参顺序，缺失的跳过 */
    List<FeCrmCustomer> selectByIds(List<Long> ids);

    /** 分页查，可按 Query 过滤（Query 为空则不过滤） */
    PageResult<FeCrmCustomer> selectPage(int pageNum, int pageSize, CustomerQuery query);

    /** 查列表（调用方必须自行限制条数上限） */
    List<FeCrmCustomer> selectList(CustomerQuery query);

    /**
     * 按客户名称**精确**查（只查未删除）。
     *
     * <p>20261102-chenweihua（BP-06）：批量导入遇到同名客户时要**更新**它，
     * 更新就得先拿到它的主键 ——
     * 而 {@code CustomerQuery.keyword} 是模糊匹配（命中名称或编号），
     * 用它会把「深圳市亿恩科技」和「深圳市亿恩科技有限公司」当成同一个，
     * 于是导入时报「已存在同名客户」却更新错了行。
     *
     * @param customerName 客户名称（精确相等）
     * @return 命中的客户；没有则返回 null
     */
    FeCrmCustomer selectByCustomerName(String customerName);

    /** 新增，返回主键 */
    Long insert(FeCrmCustomer entity);

    /** 整行更新，返回影响行数 */
    int update(FeCrmCustomer entity);

    /**
     * 批量更新（MyBatis-Plus BaseMapper.updateById(Collection) 批量重载）。
     * 20261026-chenweihua：批量写必须走 batch 接口，逐条 update 在批量编辑场景会放大成 N 次往返。
     */
    int updateBatch(List<FeCrmCustomer> entities);

    /** 逻辑删除（del_flag 置 '1'），返回影响行数 */
    int deleteById(Long id);

    /**
     * 统计同名客户数（只算未删除记录）。
     * 20261026-chenweihua：唯一性要在写库前查一次 —— 指望库约束兜底，冲突会变成
     * 用户看不懂的数据库异常；且逻辑删除的旧客户不该继续挡住同名新客户。
     *
     * @param customerName 客户名称
     * @param excludeId 需要排除的客户主键（改自身资料时传自身 id，新建时传 null）
     * @return 未删除客户中同名记录的条数
     */
    long countByCustomerName(String customerName, Long excludeId);

    /**
     * 批量设置置顶标志（BP-14）。
     *
     * <p>20261105-chenweihua：置顶是列表页上的快捷动作，
     * 一次可对多条记录生效（原型底栏「更多操作 → 置顶记录」要求「至少需选择1条数据」），
     * 所以走批量更新，不在应用层循环单条 update（规范禁 N+1）。
     *
     * @param ids  记录主键集合
     * @param flag '1' 置顶 / '0' 取消置顶
     * @return 影响行数
     */
    int updateTopFlag(List<Long> ids, String flag);


}
