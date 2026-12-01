package org.flowengine.home.infrastructure.home.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.home.domain.model.home.view.UserOftenSummary;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 常用联系人 Mapper。
 *
 * <p>SQL 投影到 {@link UserOftenSummary} record。
 */
@Mapper
public interface FeUserOftenMapper {

    /** 按用户 ID 分页查询常用联系人，联表 sys_user/sys_dept，按 use_count DESC 排序 */
    List<UserOftenSummary> selectOftenByUserId(@Param("userId") String userId,
                                              @Param("keyword") String keyword,
                                              @Param("offset") int offset,
                                              @Param("limit") int limit);

    /** 统计常用联系人数量 */
    int countByUserId(@Param("userId") String userId);

    /** 取回全部有效常用 ID（回填比对用） */
    List<String> selectAllIdsByUserId(@Param("userId") String userId);

    /** 检查 (userId, oftenUserId) 是否已加入常用 */
    int checkOftenExists(@Param("userId") String userId, @Param("oftenUserId") String oftenUserId);

    /** use_count +1, 更新 last_use_time */
    int updateUseCount(@Param("userId") String userId,
                       @Param("oftenUserId") String oftenUserId,
                       @Param("lastUseTime") LocalDateTime lastUseTime);

    /**
     * 幂等加入常用：已存在则 use_count+1 与 last_use_time 刷新，不存在则 INSERT。
     * SQL 使用 {@code ON CONFLICT}。
     */
    int insertOften(@Param("userId") String userId,
                    @Param("oftenUserId") String oftenUserId,
                    @Param("oftenUserName") String oftenUserName,
                    @Param("createBy") String createBy);

    /** 逻辑删除单条常用 */
    int deleteOften(@Param("userId") String userId, @Param("oftenUserId") String oftenUserId);

    /** 清空（逻辑删除全部） */
    int clearOften(@Param("userId") String userId);

    /**
     * 批量替换常用：先清空再批量插入新名单；
     * 插入 SQL 在 sys_user 与传入 userIds 交集基础上做 {@code ON CONFLICT} upsert。
     */
    int batchInsertOften(@Param("userId") String userId,
                         @Param("userIds") List<String> userIds,
                         @Param("createBy") String createBy);
}
