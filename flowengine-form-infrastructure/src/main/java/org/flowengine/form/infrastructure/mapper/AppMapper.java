package org.flowengine.form.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.infrastructure.form.persistence.AppPO;

import java.util.List;

/**
 * 应用 Mapper
 *
 * @author 陈伟华
 */
public interface AppMapper extends BaseMapper<AppPO> {

    /**
     * 根据ID查询应用
     * 参数用 Object 兼容 String/Long 两种调用（XML 中已做 ::bigint 显式类型转换）
     */
    AppPO selectById(@Param("id") Object id);

    /**
     * 根据UUID查询应用
     */
    AppPO selectByUuid(@Param("uuid") String uuid);

    /**
     * 根据ID列表查询应用
     */
    List<AppPO> selectByIds(@Param("ids") List<String> ids);

    /**
     * 根据分类ID查询应用列表
     */
    List<AppPO> selectByGroupId(@Param("groupId") String groupId);

    /**
     * 根据分类ID列表查询应用列表
     */
    List<AppPO> selectByGroupIds(@Param("groupIds") List<String> groupIds);

    /**
     * 查询所有应用（带排序）
     */
    List<AppPO> selectAllOrderBy(@Param("order") String order);

    /**
     * 根据条件查询应用
     */
    List<AppPO> selectByCondition(@Param("appName") String appName,
                                 @Param("appGroup") String appGroup,
                                 @Param("appShowStatus") Integer appShowStatus,
                                 @Param("order") String order);

    /**
     * 分页查询应用
     */
    List<AppPO> selectPage(@Param("appName") String appName,
                          @Param("appGroup") String appGroup,
                          @Param("appShowStatus") Integer appShowStatus,
                          @Param("appType") String appType,
                          @Param("appIndustry") String appIndustry,
                          @Param("option") String option,
                          @Param("ranking") String ranking,
                          @Param("boutique") String boutique,
                          @Param("recommend") String recommend,
                          @Param("order") String order,
                          @Param("offset") int offset,
                          @Param("limit") int limit);

    /**
     * 统计符合条件的应用数量
     */
    long countByCondition(@Param("appName") String appName,
                          @Param("appGroup") String appGroup,
                          @Param("appShowStatus") Integer appShowStatus,
                          @Param("appType") String appType,
                          @Param("appIndustry") String appIndustry,
                          @Param("option") String option,
                          @Param("ranking") String ranking,
                          @Param("boutique") String boutique,
                          @Param("recommend") String recommend);

    /**
     * 根据分类ID统计应用数量
     */
    long countByGroupId(@Param("groupId") String groupId);
}
