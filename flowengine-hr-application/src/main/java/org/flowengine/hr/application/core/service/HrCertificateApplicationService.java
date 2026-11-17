package org.flowengine.hr.application.core.service;

import org.flowengine.hr.application.core.cmd.HrCertificateCmd;
import org.flowengine.hr.application.core.query.HrCertificateQuery;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrCertificate;

import java.util.List;

/**
 * 证照应用服务接口（资源 certificate）。
 * 20261117-chenweihua：expireDate 是到期提醒依据，长期有效为空。
 */
public interface HrCertificateApplicationService {

    /** 分页列表（pageSize 上限 500） */
    PageResult<HrCertificate> page(int pageNum, int pageSize, HrCertificateQuery query);

    /** 详情，不存在抛「证照不存在或已删除」 */
    HrCertificate detail(Long id);

    /** 新增，返回主键 */
    Long create(HrCertificateCmd cmd);

    /** 修改（不碰 userId；乐观锁：revision 必带） */
    void update(HrCertificateCmd cmd);

    /** 批量逻辑删除 */
    void remove(List<Long> ids);
}