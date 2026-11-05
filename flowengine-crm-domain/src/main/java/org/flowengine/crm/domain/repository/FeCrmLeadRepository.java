package org.flowengine.crm.domain.repository;

import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmLead;
import org.flowengine.crm.domain.query.LeadQuery;

import java.util.List;

/**
 * 销售线索仓储端口。
 * 20261026-chenweihua：领域层只认这个端口，不认 Mapper（规范 §1.1 R1/R2/R3）。
 */
public interface FeCrmLeadRepository {

    /** 按主键查（只查未删除），不存在返回 null */
    FeCrmLead selectById(Long id);

    /** 按主键批量查（只查未删除），保持入参顺序，缺失的跳过 */
    List<FeCrmLead> selectByIds(List<Long> ids);

    /** 分页查，可按 Query 过滤（Query 为空则不过滤） */
    PageResult<FeCrmLead> selectPage(int pageNum, int pageSize, LeadQuery query);

    /** 查列表（调用方必须自行限制条数上限） */
    List<FeCrmLead> selectList(LeadQuery query);

    /** 新增，返回主键 */
    Long insert(FeCrmLead entity);

    /** 整行更新，返回影响行数 */
    int update(FeCrmLead entity);

    /**
     * 批量更新（MyBatis-Plus BaseMapper.updateById(Collection) 批量重载）。
     * 20261026-chenweihua：批量写必须走 batch 接口，逐条 update 在批量编辑场景会放大成 N 次往返。
     */
    int updateBatch(List<FeCrmLead> entities);

    /** 逻辑删除（del_flag 置 '1'），返回影响行数 */
    int deleteById(Long id);

    /**
     * 统计同名线索数（只算未删除记录）。
     * 20261026-chenweihua：线索重复录入会让跟进工作量翻倍，转客户时还会造出两个内容相近的客户，
     * 必须在写入前拦下。
     *
     * @param leadName 线索名称
     * @param excludeId 需要排除的线索主键（改自身资料时传自身 id，新建时传 null）
     * @return 未删除线索中同名记录的条数
     */
    long countByLeadName(String leadName, Long excludeId);

    /**
     * 按线索名称查线索（只查未删除）。
     *
     * <p>20261102-chenweihua（BP-06）：批量导入线索时用它判重 ——
     * 线索的业务身份是线索名称，同名线索多半是同一来源重复提交。
     *
     * @param leadName 线索名称
     * @return 命中的线索；没有则返回 null
     */
    FeCrmLead selectByLeadName(String leadName);

    /**
     * 统计同手机号线索数（只算未删除记录）。
     * 20261026-chenweihua：手机号是业务方识别线索的主要凭据，重复会让跟进记录挂错主体。
     *
     * @param contactPhone 联系人手机号
     * @param excludeId 需要排除的线索主键
     * @return 未删除线索中手机号相同的条数
     */
    long countByContactPhone(String contactPhone, Long excludeId);

    /**
     * 按联系电话查线索（只查未删除）。
     *
     * <p>20261102-chenweihua（BP-06）：批量导入线索时用 ——
     * 线索的业务身份是**线索名称**，联系电话是它的唯一约束之一。
     *
     * @param contactPhone 联系电话
     * @return 命中的线索；没有则返回 null
     */
    FeCrmLead selectByContactPhone(String contactPhone);

    /**
     * 统计同邮箱线索数（只算未删除记录）。
     * 20261026-chenweihua：同邮箱重复录入的线索多为同一来源重复提交，会让公共线索池被污染。
     *
     * @param contactEmail 联系人邮箱
     * @param excludeId 需要排除的线索主键
     * @return 未删除线索中邮箱相同的条数
     */
    long countByContactEmail(String contactEmail, Long excludeId);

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
