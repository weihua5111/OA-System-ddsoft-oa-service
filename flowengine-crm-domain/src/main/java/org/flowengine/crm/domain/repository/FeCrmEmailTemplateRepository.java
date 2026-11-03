package org.flowengine.crm.domain.repository;

import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmEmailTemplate;
import org.flowengine.crm.domain.query.EmailTemplateQuery;

import java.util.List;
import java.util.Map;

/**
 * 邮件模板仓储端口（BP-07）。
 *
 * <p>20261102-chenweihua：与短信模板同构，只是字段多一个「模板正文」。
 */
public interface FeCrmEmailTemplateRepository {

    /** 按主键查（只查未删除），不存在返回 null */
    FeCrmEmailTemplate selectById(Long id);

    /** 分页查，可按查询条件过滤 */
    PageResult<FeCrmEmailTemplate> selectPage(int pageNum, int pageSize, EmailTemplateQuery query);

    /** 查列表（调用方必须自行限制条数上限） */
    List<FeCrmEmailTemplate> selectList(EmailTemplateQuery query);

    /** 按分类 id 统计模板数（分类管理面板的「模板数量」列，禁 N+1） */
    Map<Long, Long> countByCategoryIds(List<Long> categoryIds);

    /** 新增，返回主键 */
    Long insert(FeCrmEmailTemplate entity);

    /** 整行更新，返回影响行数 */
    int update(FeCrmEmailTemplate entity);

    /** 逻辑删除（del_flag 置 '1'），返回影响行数 */
    int deleteById(Long id);
}
