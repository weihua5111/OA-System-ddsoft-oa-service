package org.flowengine.reservation.domain.repository;

import org.flowengine.reservation.domain.common.PageResult;
import org.flowengine.reservation.domain.entity.FeRsvSlotException;

import java.time.LocalDate;
import java.util.List;

/**
 * 时段例外仓储。
 * 20261007-chenweihua：领域层只认这个端口，不认 Mapper。
 */
public interface FeRsvSlotExceptionRepository {

    /**
     * 查某服务某日期生效的例外。
     * 时段生成与查询都要读它：生成时按例外收窄或关闭档位，
     * 查询时按例外把已生成但已关闭的时段标记为不可约。
     *
     * @param serviceId  服务主键
     * @param resourceId 资源主键，可空（服务级例外）
     * @param date       目标日期
     * @return 例外列表，无则返回空列表
     */
    List<FeRsvSlotException> listByDate(Long serviceId, Long resourceId, LocalDate date);

    /**
     * 查某服务的全部例外，供后台管理页与批量改期用。
     *
     * @param serviceId 服务主键
     * @return 例外列表，无则返回空列表
     */
    List<FeRsvSlotException> listByServiceId(Long serviceId);

    /**
     * 按主键查例外（只查未删除）。
     *
     * @param id 例外主键
     * @return 例外实体，不存在返回 null
     */
    FeRsvSlotException selectById(Long id);

    /**
     * 新增例外。
     *
     * @param exception 例外实体
     * @return 影响行数
     */
    int insert(FeRsvSlotException exception);

    /**
     * 整行更新例外。
     *
     * @param exception 例外实体，必须带 id
     * @return 影响行数
     */
    int update(FeRsvSlotException exception);

    /**
     * 逻辑删除例外，带 del_flag='0' 谓词。
     *
     * @param id 例外主键
     * @return 影响行数
     */
    int deleteById(Long id);

    /**
     * 分页查时段例外（仅未删除），供后台管理页。
     *
     * @param pageNum  页码（从 1 开始）
     * @param pageSize 每页条数
     * @param keyword 名称/编码模糊匹配，为空则不限
     * @return 分页结果
     */
    PageResult<FeRsvSlotException> selectPage(int pageNum, int pageSize, String keyword);
}
