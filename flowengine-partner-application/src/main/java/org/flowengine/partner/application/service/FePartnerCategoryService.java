package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerCategoryCmd;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerCategory;
import org.flowengine.partner.domain.query.FePartnerCategoryQuery;

import java.util.List;

/**
 * 伙伴分类应用服务接口（契约 00 卷命名：FePartner{资源}Service + Impl）。
 * 20261115-chenweihua：company 档通用 CRUD，无 owner 收敛。
 */
public interface FePartnerCategoryService {

    /** 分页列表（company 档不收敛，pageSize 上限 500） */
    PageResult<FePartnerCategory> page(int pageNum, int pageSize, FePartnerCategoryQuery query);

    /** 详情，不存在抛「分类不存在或已删除」 */
    FePartnerCategory detail(Long id);

    /** 新增，返回主键；同类型编码唯一 */
    Long create(PartnerCategoryCmd cmd);

    /** 修改（乐观锁：version 必带，冲突报固定文案） */
    void update(PartnerCategoryCmd cmd);

    /** 批量逻辑删除 */
    void remove(List<Long> ids);
}