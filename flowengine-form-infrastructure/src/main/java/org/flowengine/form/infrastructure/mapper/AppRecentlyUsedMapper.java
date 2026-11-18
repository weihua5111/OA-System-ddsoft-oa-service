package org.flowengine.form.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.infrastructure.form.persistence.AppRecentlyUsedPO;

import java.util.List;

/**
 * 最近使用应用 Mapper
 *
 * @author 陈伟华
 */
public interface AppRecentlyUsedMapper extends BaseMapper<AppRecentlyUsedPO> {

    /**
     * 根据用户ID查询最近使用的应用
     */
    List<AppRecentlyUsedPO> selectByUserId(@Param("userId") String userId);

    /**
     * 根据用户ID和应用ID查询
     */
    AppRecentlyUsedPO selectByUserIdAndAppId(@Param("userId") String userId, @Param("appId") String appId);

    /**
     * 20261118-chenweihua：点击计数原子累加（无则插入、有则 click_nums+1），
     * 依赖唯一索引 (user_id, app_id)，并发点击不丢次数
     */
    int upsertClick(@Param("id") String id, @Param("userId") String userId,
                    @Param("appId") String appId, @Param("source") String source);

    /**
     * 更新点击次数
     */
    int updateClickNums(@Param("userId") String userId, @Param("appId") String appId,
                        @Param("clickNums") Integer clickNums);

    /**
     * 根据用户ID删除所有记录
     */
    int deleteByUserId(@Param("userId") String userId);
}
