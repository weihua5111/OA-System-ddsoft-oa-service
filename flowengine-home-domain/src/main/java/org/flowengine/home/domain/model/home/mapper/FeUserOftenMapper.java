package org.flowengine.home.domain.model.home.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.home.domain.model.home.entity.FeUserOftenPO;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 常用功能 Mapper
 */
@Mapper
public interface FeUserOftenMapper {

    List<Map<String, Object>> selectOftenByUserId(@Param("userId") String userId, @Param("keyword") String keyword, @Param("offset") int offset, @Param("limit") int limit);

    int countByUserId(@Param("userId") String userId);

    int checkOftenExists(@Param("userId") String userId, @Param("oftenUserId") String oftenUserId);

    int updateUseCount(@Param("userId") String userId, @Param("oftenUserId") String oftenUserId, @Param("lastUseTime") LocalDateTime lastUseTime);

    int insertOften(@Param("userId") String userId, @Param("oftenUserId") String oftenUserId, @Param("oftenUserName") String oftenUserName, @Param("createBy") String createBy);

    int deleteOften(@Param("userId") String userId, @Param("oftenUserId") String oftenUserId);

    int clearOften(@Param("userId") String userId);

    int batchInsertOften(@Param("userId") String userId, @Param("userIds") List<String> userIds, @Param("createBy") String createBy);
}
