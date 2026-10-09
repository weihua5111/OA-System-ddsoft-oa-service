package org.flowengine.reservation.domain.repository;

import org.flowengine.reservation.domain.common.PageResult;
import org.flowengine.reservation.domain.entity.FeRsvServiceArea;

import java.util.List;

/**
 * 服务范围（地理围栏）仓储。
 * 20261007-chenweihua：领域层只认这个端口，不认 Mapper。
 */
public interface FeRsvServiceAreaRepository {

    /**
     * 按主键查（只查未删除）。
     *
     * @param id 服务范围主键
     * @return 服务范围实体，不存在返回 null
     */
    FeRsvServiceArea selectById(Long id);

    /**
     * 列出全部启用的服务范围，供派单时筛候选用。
     *
     * @return 服务范围列表
     */
    List<FeRsvServiceArea> listEnabled();

    /**
     * 列出某服务的服务范围。
     *
     * <p>本表没有 service_id 列——围栏是全局地理数据，
     * 多个服务（如上门维修与紧急抢修）会共用同一套围栏。
     * 服务与围栏的关联由运行域的服务配置承担，这里只提供围栏全集。
     *
     * @return 服务范围列表
     */
    List<FeRsvServiceArea> listAll();

    /**
     * 新增服务范围。
     *
     * @param area 服务范围实体
     * @return 主键
     */
    Long insert(FeRsvServiceArea area);

    /**
     * 整行更新服务范围。
     *
     * @param area 服务范围实体，必须带 id
     * @return 影响行数
     */
    int update(FeRsvServiceArea area);

    /**
     * 逻辑删除服务范围，带 del_flag='0' 谓词。
     *
     * @param id 服务范围主键
     * @return 影响行数
     */
    int deleteById(Long id);

    /**
     * 分页查服务范围（仅未删除），供后台管理页。
     *
     * @param pageNum  页码（从 1 开始）
     * @param pageSize 每页条数
     * @param keyword 名称/编码模糊匹配，为空则不限
     * @return 分页结果
     */
    PageResult<FeRsvServiceArea> selectPage(int pageNum, int pageSize, String keyword);
}