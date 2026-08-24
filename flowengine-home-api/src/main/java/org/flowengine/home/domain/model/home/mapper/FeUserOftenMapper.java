package org.flowengine.home.domain.model.home.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.home.domain.model.home.entity.FeUserOftenPO;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 20260328-陈伟华-用户常用联系人 Mapper接口
 */
@Mapper
public interface FeUserOftenMapper extends BaseMapper<FeUserOftenPO> {

    /**
     * 20260328-陈伟华-分页查询常用联系人
     */
    List<Map<String, Object>> selectOftenByUserId(@Param("userId") String userId,
                                                    @Param("keyword") String keyword,
                                                    @Param("offset") int offset,
                                                    @Param("limit") int limit);

    /**
     * 20260328-陈伟华-统计常用联系人数量
     */
    int countByUserId(@Param("userId") String userId);

    /**
     * 20260328-陈伟华-检查是否存在
     */
    int checkOftenExists(@Param("userId") String userId, @Param("oftenUserId") String oftenUserId);

    /**
     * 20260328-陈伟华-添加常用联系人
     */
    int insertOften(@Param("userId") String userId,
                    @Param("oftenUserId") String oftenUserId,
                    @Param("oftenUserName") String oftenUserName,
                    @Param("createBy") String createBy);

    /**
     * 20260328-陈伟华-更新使用次数
     */
    int updateUseCount(@Param("userId") String userId,
                        @Param("oftenUserId") String oftenUserId,
                        @Param("lastUseTime") LocalDateTime lastUseTime);

    /**
     * 20260328-陈伟华-移除常用联系人
     */
    int deleteOften(@Param("userId") String userId, @Param("oftenUserId") String oftenUserId);

    /**
     * 20260328-陈伟华-批量设置常用联系人
     */
    int batchInsertOften(@Param("userId") String userId,
                          @Param("userIds") List<String> userIds,
                          @Param("createBy") String createBy);

    /**
     * 20260328-陈伟华-清理所有常用联系人
     */
    int clearOften(@Param("userId") String userId);
}
