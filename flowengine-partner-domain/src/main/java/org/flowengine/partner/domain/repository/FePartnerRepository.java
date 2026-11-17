package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.query.FePartnerQuery;

import java.util.List;

/**
 * 伙伴主档仓储端口。
 * 20261115-chenweihua：领域层只认这个端口，不认 Mapper（契约 00 卷分层纪律 R1/R2/R3）。
 */
public interface FePartnerRepository {

    /** 按主键查（只查未删除），不存在返回 null */
    FePartner selectById(Long id);

    /** 分页查，可按 Query 过滤（Query 为空则不过滤） */
    PageResult<FePartner> selectPage(int pageNum, int pageSize, FePartnerQuery query);

    /** 新增，返回主键 */
    Long insert(FePartner entity);

    /**
     * 整行更新（乐观锁：WHERE version=入参 version，命中则 version+1）。
     * 返回影响行数：0 表示版本冲突或记录已删除，由应用层翻译成固定业务文案。
     */
    int update(FePartner entity);

    /** 批量逻辑删除（del_flag 置 '1'），返回影响行数 */
    int deleteByIds(List<Long> ids);

    /**
     * 统计同信用代码伙伴数（只算未删除记录）。
     * 唯一性要在写库前查一次 —— 指望库约束兜底，冲突会变成用户看不懂的数据库异常；
     * 且逻辑删除的旧伙伴不该继续挡住同代码新伙伴。
     *
     * @param creditCode 统一社会信用代码
     * @param excludeId  需要排除的伙伴主键（改自身资料时传自身 id，新建时传 null）
     * @return 未删除伙伴中同信用代码记录的条数
     */
    long countByCreditCode(String creditCode, Long excludeId);

    /**
     * 取指定归属条件下的伙伴 id 集合（只算未删除记录），供 owner 档子资源列表收敛。
     * 子资源表无 owner_id / dept_id 列，归属借父伙伴推导：先由数据范围解析出
     * owner_id 或 dept_id 过滤，再取伙伴 id 集合，子资源用 partner_id IN (集合) 收敛。
     *
     * @param ownerId 归属人过滤（mine 档非空，其余为 null）
     * @param deptId  归属部门过滤（dept 档非空，其余为 null）
     * @return 命中归属条件的伙伴 id 列表；两者皆 null 时返回全部未删除伙伴 id（调用方应避免此情形）
     */
    List<Long> selectIdsForScope(Long ownerId, Long deptId);

    /**
     * 批量按主键查（只查未删除），供 360 / health / merge 批量加载（禁止 N+1）。
     *
     * @param ids 主键集合；null 或空列表返回空结果
     */
    List<FePartner> selectByIds(List<Long> ids);

    /**
     * 按归属条件查伙伴实体列表（只查未删除），供 stats / duplicate-check 使用。
     * 与 {@link #selectIdsForScope(Long, Long)} 同一归属口径，但返回整行。
     *
     * @param ownerId 归属人过滤（mine 档非空，其余为 null）
     * @param deptId  归属部门过滤（dept 档非空，其余为 null）
     * @return 命中归属条件的伙伴列表；两者皆 null 时返回全部未删除伙伴（duplicate-check 全局查重 / 超管 all）
     */
    List<FePartner> selectByScope(Long ownerId, Long deptId);
}