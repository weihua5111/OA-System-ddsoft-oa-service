package org.flowengine.community.infrastructure.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.community.persistence.EbookShelfPO;
import org.flowengine.community.infrastructure.community.persistence.EbookFavoritePO;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 电子书架Mapper
 */
@Mapper
public interface EbookShelfMapper extends BaseMapper<EbookShelfPO> {

    /**
     * 获取用户书架列表
     */
    List<Map<String, Object>> selectShelfByUserId(@Param("userId") String userId);

    /**
     * 检查书架是否已存在
     */
    int checkExists(@Param("ebookId") Long ebookId, @Param("userId") String userId);

    /**
     * 更新阅读进度
     */
    int updateReadProgress(
            @Param("ebookId") Long ebookId,
            @Param("userId") String userId,
            @Param("chapterId") Long chapterId,
            @Param("progress") Integer progress,
            @Param("updateTime") LocalDateTime updateTime);
}
