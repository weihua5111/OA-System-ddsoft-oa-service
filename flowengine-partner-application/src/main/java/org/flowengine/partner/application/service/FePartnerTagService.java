package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerTagCmd;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerTag;
import org.flowengine.partner.domain.query.FePartnerTagQuery;

import java.util.List;

/**
 * 伙伴标签应用服务接口（契约 00 卷命名）。
 * 20261115-chenweihua：company 档通用 CRUD，无 owner 收敛。
 */
public interface FePartnerTagService {

    /** 分页列表（company 档不收敛，pageSize 上限 500） */
    PageResult<FePartnerTag> page(int pageNum, int pageSize, FePartnerTagQuery query);

    /** 详情，不存在抛「标签不存在或已删除」 */
    FePartnerTag detail(Long id);

    /** 新增，返回主键；标签名唯一 */
    Long create(PartnerTagCmd cmd);

    /** 修改（乐观锁：version 必带，冲突报固定文案） */
    void update(PartnerTagCmd cmd);

    /** 批量逻辑删除 */
    void remove(List<Long> ids);
}