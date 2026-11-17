package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerIdentityRegister;

import java.util.Collection;

/**
 * 门户注册申请仓储端口（契约 05 卷 §5.6 专项族 identity）。
 * 20261116-chenweihua：应用层只依赖本端口，实现见 infrastructure。
 * 注册前主体数据无 partnerId；selectPage 按 status 过滤（非空时），供注册进度/审核列表读面。
 */
public interface FePartnerIdentityRegisterRepository {

    /** 分页（status 非空时按注册状态过滤） */
    PageResult<FePartnerIdentityRegister> selectPage(int pageNum, int pageSize, String status);

    /** 按主键查（只查未删除），不存在返回 null */
    FePartnerIdentityRegister selectById(Long id);

    /** 新增，返回主键 */
    Long insert(FePartnerIdentityRegister entity);

    /** 整行更新（乐观锁），返回影响行数：0 表示版本冲突或已删除 */
    int update(FePartnerIdentityRegister entity);

    /** 逻辑删（del_flag 置 1），返回影响行数 */
    int deleteByIds(Collection<Long> ids);
}