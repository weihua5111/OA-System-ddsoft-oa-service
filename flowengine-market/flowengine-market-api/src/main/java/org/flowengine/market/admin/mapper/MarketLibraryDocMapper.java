package org.flowengine.market.admin.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;
import org.flowengine.market.admin.domain.entity.MarketLibraryDoc;

/**
 * 文库文档 Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface MarketLibraryDocMapper extends BaseMapper<MarketLibraryDoc> {

    /**
     * 递增下载数
     */
    @Update("UPDATE market_library_doc SET download_count = download_count + 1 WHERE id = #{id}")
    void incrementDownloadCount(@Param("id") String id);

    /**
     * 递增预览数
     */
    @Update("UPDATE market_library_doc SET preview_count = preview_count + 1 WHERE id = #{id}")
    void incrementPreviewCount(@Param("id") String id);
}
