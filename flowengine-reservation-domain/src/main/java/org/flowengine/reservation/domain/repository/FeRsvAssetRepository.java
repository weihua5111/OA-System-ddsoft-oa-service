package org.flowengine.reservation.domain.repository;

import org.flowengine.reservation.domain.common.PageResult;
import org.flowengine.reservation.domain.entity.FeRsvAsset;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 资产仓储。
 * 20261007-chenweihua：领域层只认这个端口，不认 Mapper。
 */
public interface FeRsvAssetRepository {

    /**
     * 按资产编号查（只查未删除）。
     *
     * @param assetNo 资产编号
     * @return 资产实体，不存在返回 null
     */
    FeRsvAsset selectByAssetNo(String assetNo);

    /**
     * 按主键查（只查未删除）。
     *
     * @param id 资产主键
     * @return 资产实体，不存在返回 null
     */
    FeRsvAsset selectById(Long id);

    /**
     * 按 ID 批量查，用于工单详情一次性补齐资产信息（避免 N+1 查询）。
     *
     * @param ids 资产主键列表
     * @return 资产列表
     */
    List<FeRsvAsset> selectByIds(List<Long> ids);

    /**
     * 按分类路径前缀查资产。
     *
     * <p>用路径前缀而非自连接，是为了让「列出所有打印设备」这类查询
     * 一条 SQL 就能完成；分类层级浅，误匹配（比如「打印机」命中「打印机耗材」）由调用方用完整路径规避。
     *
     * @param categoryPath 分类路径前缀
     * @return 资产列表
     */
    List<FeRsvAsset> listByCategoryPrefix(String categoryPath);

    /**
     * 分页查资产。
     *
     * @param pageNum  页码（从 1 开始）
     * @param pageSize 每页条数
     * @param categoryPath 分类路径前缀，为空则不限
     * @param deptId      归属部门，为空则不限
     * @param status      状态，为空则不限
     * @param keyword     编号/名称/型号模糊匹配，为空则不限
     * @return 分页结果
     */
    PageResult<FeRsvAsset> selectPage(int pageNum, int pageSize, String categoryPath, Long deptId,
                                 String status, String keyword);

    /**
     * 查维保即将到期的资产（用于到期提醒）。
     *
     * @param deadline 截止时间
     * @param limit    最多返回条数，防止一次拉出全表
     * @return 资产列表
     */
    List<FeRsvAsset> listWarrantyExpiringBefore(LocalDateTime deadline, int limit);

    /**
     * 新增资产。
     *
     * @param asset 资产实体
     * @return 资产主键
     */
    Long insert(FeRsvAsset asset);

    /**
     * 整行更新资产。
     *
     * @param asset 资产实体，必须带 id
     * @return 影响行数
     */
    int update(FeRsvAsset asset);

    /**
     * 逻辑删除资产，带 del_flag='0' 谓词。
     *
     * @param id 资产主键
     * @return 影响行数
     */
    int deleteById(Long id);

    /**
     * 资产编号是否已被占用。
     *
     * @param assetNo  待校验编号
     * @param excludeId 修改时排除自身主键，新增传 null
     * @return true=已存在
     */
    boolean existsByAssetNo(String assetNo, Long excludeId);
}