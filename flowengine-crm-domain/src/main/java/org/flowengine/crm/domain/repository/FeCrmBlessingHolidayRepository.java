package org.flowengine.crm.domain.repository;

import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmBlessingHoliday;
import org.flowengine.crm.domain.query.BlessingHolidayQuery;

import java.util.List;

/**
 * 节假日清单仓储端口（BP-07）。
 *
 * <p>20261102-chenweihua：领域层只认端口（规范 R1/R2/R4）；
 * 实现落在基础设施侧，用 MyBatis-Plus 的条件构造器查询，零 XML、零裸 SQL。
 */
public interface FeCrmBlessingHolidayRepository {

    /** 按主键查（只查未删除），不存在返回 null */
    FeCrmBlessingHoliday selectById(Long id);

    /** 分页查，可按查询条件过滤 */
    PageResult<FeCrmBlessingHoliday> selectPage(int pageNum, int pageSize, BlessingHolidayQuery query);

    /** 查列表（调用方必须自行限制条数上限） */
    List<FeCrmBlessingHoliday> selectList(BlessingHolidayQuery query);

    /** 新增，返回主键 */
    Long insert(FeCrmBlessingHoliday entity);

    /** 整行更新，返回影响行数 */
    int update(FeCrmBlessingHoliday entity);

    /** 逻辑删除（del_flag 置 '1'），返回影响行数 */
    int deleteById(Long id);
}
