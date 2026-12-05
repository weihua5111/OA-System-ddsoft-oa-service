package org.flowengine.admin.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.admin.domain.model.market.entity.PriceEntity;

import java.util.List;

/**
 * 价格 Mapper 接口
 */
@Mapper
public interface PriceMapper extends BaseMapper<PriceEntity> {

    /**
     * 分页查询价格列表
     *
     * @param page 分页参数
     * @param name 价格名称
     * @param productName 产品名称
     * @param createBy 创建者
     * @param state 状态
     * @return 分页结果
     */
    @Select("""
        SELECT * FROM fe_price
        WHERE del_flag = 0
        <if test='name != null and name != ""'>
            AND name LIKE CONCAT('%', #{name}, '%')
        </if>
        <if test='productName != null and productName != ""'>
            AND product_name LIKE CONCAT('%', #{productName}, '%')
        </if>
        <if test='createBy != null and createBy != ""'>
            AND create_by LIKE CONCAT('%', #{createBy}, '%')
        </if>
        <if test='state != null'>
            AND state = #{state}
        </if>
        ORDER BY create_date DESC
        """)
    IPage<PriceEntity> selectPricePage(
            Page<PriceEntity> page,
            @Param("name") String name,
            @Param("productName") String productName,
            @Param("createBy") String createBy,
            @Param("state") Integer state
    );

    /**
     * 根据价格ID查询
     *
     * @param priceId 价格ID
     * @return 价格信息
     */
    @Select("SELECT * FROM fe_price WHERE price_id = #{priceId} AND del_flag = 0")
    PriceEntity selectByPriceId(@Param("priceId") String priceId);

    /**
     * 统计价格总数
     *
     * @return 总数
     */
    @Select("SELECT COUNT(1) FROM fe_price WHERE del_flag = 0")
    long countTotal();

    /**
     * 统计上线价格数量
     *
     * @return 上线数量
     */
    @Select("SELECT COUNT(1) FROM fe_price WHERE del_flag = 0 AND state = 0")
    long countOnline();

    /**
     * 统计下线价格数量
     *
     * @return 下线数量
     */
    @Select("SELECT COUNT(1) FROM fe_price WHERE del_flag = 0 AND state = 1")
    long countOffline();

    /**
     * 更新状态
     *
     * @param priceId 价格ID
     * @param state 新状态
     * @return 影响行数
     */
    @Update("UPDATE fe_price SET state = #{state}, update_time = NOW() WHERE price_id = #{priceId}")
    int updateState(@Param("priceId") String priceId, @Param("state") Integer state);

    /**
     * 批量更新状态
     *
     * @param priceIds 价格ID列表
     * @param state 新状态
     * @return 影响行数
     */
    @Update("<script>" +
            "UPDATE fe_price SET state = #{state}, update_time = NOW() WHERE price_id IN " +
            "<foreach item='item' index='index' collection='priceIds' open='(' separator=',' close=')'>" +
            "#{item}" +
            "</foreach>" +
            "</script>")
    int updateStateBatch(@Param("priceIds") List<String> priceIds, @Param("state") Integer state);

    /**
     * 逻辑删除价格
     *
     * @param priceId 价格ID
     * @return 影响行数
     */
    @Update("UPDATE fe_price SET del_flag = 1, update_time = NOW() WHERE price_id = #{priceId}")
    int deleteByPriceId(@Param("priceId") String priceId);

    /**
     * 批量逻辑删除价格
     *
     * @param priceIds 价格ID列表
     * @return 影响行数
     */
    @Update("<script>" +
            "UPDATE fe_price SET del_flag = 1, update_time = NOW() WHERE price_id IN " +
            "<foreach item='item' index='index' collection='priceIds' open='(' separator=',' close=')'>" +
            "#{item}" +
            "</foreach>" +
            "</script>")
    int deleteBatchByPriceIds(@Param("priceIds") List<String> priceIds);

    /**
     * 复制价格时查询最大排序值
     *
     * @param productId 产品ID
     * @return 最大排序值
     */
    @Select("SELECT COALESCE(MAX(substring(name from '^[-]?\\d+')::integer), 0) FROM fe_price WHERE product_id = #{productId} AND del_flag = 0")
    Integer selectMaxSortByProductId(@Param("productId") String productId);
}
