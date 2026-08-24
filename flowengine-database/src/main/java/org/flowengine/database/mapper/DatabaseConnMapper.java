package org.flowengine.database.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.database.domain.entity.DatabaseConnection;
import org.flowengine.database.domain.vo.DatabaseConnectionVo;

import java.util.List;

/**
 * 数据库连接Mapper
 *
 * @author 陈伟华
 */
@Mapper
public interface DatabaseConnMapper extends BaseMapper<DatabaseConnection> {

    /**
     * 查询默认连接
     *
     * @return 默认连接
     */
    DatabaseConnection selectDefault();

    /**
     * 查询启用的连接列表
     *
     * @return 连接列表
     */
    List<DatabaseConnection> selectEnabledList();

    /**
     * 根据连接类型查询
     *
     * @param connectionType 连接类型
     * @return 连接列表
     */
    List<DatabaseConnection> selectByType(@Param("connectionType") String connectionType);

    /**
     * 更新默认连接状态
     *
     * @param id 连接ID
     * @return 影响行数
     */
    int updateDefaultStatus(@Param("id") Long id);

    /**
     * 清除所有默认状态
     *
     * @return 影响行数
     */
    int clearAllDefaultStatus();

    /**
     * 更新连接状态
     *
     * @param id     连接ID
     * @param status 状态
     * @return 影响行数
     */
    int updateStatus(@Param("id") Long id, @Param("status") Integer status);

    /**
     * 分页查询连接列表
     *
     * @param keyword 关键词
     * @param type    数据库类型
     * @param offset  偏移量
     * @param pageSize 每页大小
     * @return 连接VO列表
     */
    List<DatabaseConnectionVo> selectPage(
            @Param("keyword") String keyword,
            @Param("type") String type,
            @Param("offset") int offset,
            @Param("pageSize") int pageSize);

    /**
     * 查询连接总数
     *
     * @param keyword 关键词
     * @param type    数据库类型
     * @return 总数
     */
    long selectCount(
            @Param("keyword") String keyword,
            @Param("type") String type);
}
