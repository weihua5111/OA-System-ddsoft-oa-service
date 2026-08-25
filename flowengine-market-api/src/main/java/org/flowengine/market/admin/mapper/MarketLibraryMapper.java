package org.flowengine.market.admin.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;
import org.flowengine.market.admin.domain.entity.MarketLibrary;

/**
 * 文库 Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface MarketLibraryMapper extends BaseMapper<MarketLibrary> {

    /**
     * 递增文档数
     */
    @Update("UPDATE market_library SET doc_count = doc_count + 1 WHERE id = #{id}")
    void incrementDocCount(@Param("id") String id);

    /**
     * 递减文档数
     */
    @Update("UPDATE market_library SET doc_count = doc_count - 1 WHERE id = #{id} AND doc_count > 0")
    void decrementDocCount(@Param("id") String id);

    /**
     * 递增下载数
     */
    @Update("UPDATE market_library SET download_count = download_count + 1 WHERE id = #{id}")
    void incrementDownloadCount(@Param("id") String id);
}
