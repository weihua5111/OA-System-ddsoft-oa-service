package org.flowengine.crm.domain.repository;

import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmSmsTemplate;
import org.flowengine.crm.domain.query.SmsTemplateQuery;

import java.util.List;
import java.util.Map;

/**
 * 短信模板仓储端口（BP-07）。
 *
 * <p>20261102-chenweihua：领域层只认端口（规范 R1/R2/R4）；
 * 实现落在基础设施侧，用 MyBatis-Plus 的条件构造器查询，零 XML、零裸 SQL。
 */
public interface FeCrmSmsTemplateRepository {

    /** 按主键查（只查未删除），不存在返回 null */
    FeCrmSmsTemplate selectById(Long id);

    /** 分页查，可按查询条件过滤 */
    PageResult<FeCrmSmsTemplate> selectPage(int pageNum, int pageSize, SmsTemplateQuery query);

    /** 查列表（调用方必须自行限制条数上限） */
    List<FeCrmSmsTemplate> selectList(SmsTemplateQuery query);

    /**
     * 按分类 id 统计模板数。
     *
     * <p>分类管理面板有一列「模板数量」——
     * 这个数**必须一次查完再回填**，不能逐个分类去数（那是 N+1）。
     */
    Map<Long, Long> countByCategoryIds(List<Long> categoryIds);

    /** 新增，返回主键 */
    Long insert(FeCrmSmsTemplate entity);

    /** 整行更新，返回影响行数 */
    int update(FeCrmSmsTemplate entity);

    /** 逻辑删除（del_flag 置 '1'），返回影响行数 */
    int deleteById(Long id);
}
