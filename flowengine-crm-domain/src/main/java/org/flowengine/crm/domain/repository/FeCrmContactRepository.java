package org.flowengine.crm.domain.repository;

import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmContact;
import org.flowengine.crm.domain.query.ContactQuery;

import java.util.List;

/**
 * 联系人仓储端口。
 * 20261026-chenweihua：领域层只认这个端口，不认 Mapper（规范 §1.1 R1/R2/R3）。
 */
public interface FeCrmContactRepository {

    /** 按主键查（只查未删除），不存在返回 null */
    FeCrmContact selectById(Long id);

    /** 按主键批量查（只查未删除），保持入参顺序，缺失的跳过 */
    List<FeCrmContact> selectByIds(List<Long> ids);

    /** 分页查，可按 Query 过滤（Query 为空则不过滤） */
    PageResult<FeCrmContact> selectPage(int pageNum, int pageSize, ContactQuery query);

    /** 查列表（调用方必须自行限制条数上限） */
    List<FeCrmContact> selectList(ContactQuery query);

    /**
     * 按客户主键查其全部联系人（未删除）。
     * 20261026-chenweihua：合并客户时需要把源客户的联系人整体迁到目标客户，
     * 这条查询走 idx_crm_contact_customer 索引，是合并路径上唯一的入口。
     *
     * @param customerId 客户主键
     * @return 该客户下的联系人，空则返回空列表
     */
    List<FeCrmContact> selectByCustomerId(Long customerId);

    /** 新增，返回主键 */
    Long insert(FeCrmContact entity);

    /** 整行更新，返回影响行数 */
    int update(FeCrmContact entity);

    /**
     * 批量更新（MyBatis-Plus BaseMapper.updateById(Collection) 批量重载）。
     * 20261026-chenweihua：批量写必须走 batch 接口，逐条 update 在批量编辑场景会放大成 N 次往返。
     */
    int updateBatch(List<FeCrmContact> entities);

    /** 逻辑删除（del_flag 置 '1'），返回影响行数 */
    int deleteById(Long id);

    /**
     * 统计同手机号联系人数（只算未删除记录）。
     * 20261026-chenweihua：一个手机号对应多个联系人时，打电话过去不知道该找谁，
     * 且同一自然人会被重复挂到不同客户名下。
     *
     * @param phone 手机号
     * @param excludeId 需要排除的联系人主键（改自身资料时传自身 id，新建时传 null）
     * @return 未删除联系人中手机号相同的条数
     */
    long countByPhone(String phone, Long excludeId);

    /**
     * 按手机号查联系人（只查未删除）。
     *
     * <p>20261102-chenweihua（BP-06）：批量导入联系人时用 ——
     * 联系人的业务身份是**手机号**（同名不同人太常见，按姓名判重会错并），
     * 所以导入判重走「手机号命中已有联系人 ⇒ 更新那一条」。
     *
     * @param phone 手机号
     * @return 命中的联系人；没有则返回 null
     */
    FeCrmContact selectByPhone(String phone);

    /**
     * 统计同邮箱联系人数（只算未删除记录）。
     * 20261026-chenweihua：邮箱是跨客户识别同一自然人的唯一线索，重复即重复建档。
     *
     * @param email 邮箱
     * @param excludeId 需要排除的联系人主键
     * @return 未删除联系人中邮箱相同的条数
     */
    long countByEmail(String email, Long excludeId);

    /**
     * 统计同微信号联系人数（只算未删除记录）。
     * 20261026-chenweihua：微信号在部分行业是首选联系方式，重复同样意味着重复建档。
     *
     * @param wechat 微信号
     * @param excludeId 需要排除的联系人主键
     * @return 未删除联系人中微信号相同的条数
     */
    long countByWechat(String wechat, Long excludeId);
}
