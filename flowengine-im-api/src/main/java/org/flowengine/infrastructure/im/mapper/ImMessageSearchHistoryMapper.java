package org.flowengine.infrastructure.im.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.infrastructure.im.po.ImMessageSearchHistoryPO;

/**
 * IM消息搜索历史 Mapper
 * 
 * 注意：XML 中已定义 selectHotSearchKeywords 和 selectUserSearchHistory
 */
@Mapper
public interface ImMessageSearchHistoryMapper extends BaseMapper<ImMessageSearchHistoryPO> {

    /**
     * 获取热门搜索关键词（使用 XML 定义）
     */
    java.util.List<String> selectHotSearchKeywords(@Param("limit") int limit);

    /**
     * 获取用户搜索历史（使用 XML 定义）
     */
    java.util.List<ImMessageSearchHistoryPO> selectUserSearchHistory(@Param("userId") String userId, @Param("limit") int limit);

    int insert(ImMessageSearchHistoryPO entity);
}
