package org.flowengine.admin.infrastructure.business.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 问题管理（知识库栏目 / 分类）专用 Mapper
 * <p>
 * 20261104-chenweihua：新增。只读写 knowledge_column / knowledge_class /
 * knowledge_column_user / knowledge_class_user 四张知识库表，
 * 不触碰 info_column、fe_cms_category（个人设置-应用分类在用，语义保持不变）。
 * <p>
 * 20261104-chenweihua：全部 SQL 按库中真实 DDL 显式写列，不复用 community 侧的
 * PO 与 XML，原因有两点，都是会导致运行期报错的硬伤：
 * 1. 人权限表 knowledge_column_user / knowledge_class_user 的真实列只有
 * id、column_id(class_id)、user_id、user_name、user_type、tenant_code、tenant_id，
 * 既没有 del_flag 也没有 create_by/create_time/update_by/update_time，
 * 而 community 侧 XML 的 batchInsert、deleteByColumnId 全按 type、del_flag 来写，
 * 一旦调用必然 PostgreSQL "column does not exist"；
 * 2. community 侧 PO 上 @TableName 带 qs_ 前缀，库里根本没有对应的表，
 * 所以 MyBatis-Plus 的通用 insert/updateById 也不能用。
 * 主表（栏目、分类）确有 del_flag 与审计列，仍按真实列名书写。
 * <p>
 * 20261104-chenweihua：列清单一律不写 tenant_id，由租户拦截器（tenant.enable=true，
 * 见 MybatisPlusConfig#registerTenantLineInterceptor）在 SELECT/UPDATE/DELETE 上自动补条件、
 * 在 INSERT 上自动补列值；人权限的 user_type 按原样字符串取出，转数值放在服务层，
 * 以免 SQL 里出现 ::int8 之类的 PostgreSQL 专有写法与拦截器解析冲突。
 * <p>
 * 列表查询一次性把人权限行全部取出后在内存分组，避免按行查询产生 N+1。
 * PostgreSQL 下 map-underscore-to-camel-case 对 Map 结果不生效，驼峰键一律用双引号别名保留。
 *
 * @author ChenWeihua
 */
@Mapper
public interface QuestionKnowledgeMapper {

    // ==================== 查询 ====================

    /**
     * 20261104-chenweihua：新增，查询未删除的知识库栏目（按 sort、id 升序）
     * 返回键：id（bigint→Long）、moduleId（varchar→String）、name、sort、managerAuth
     */
    @Select("SELECT c.id, c.module_id AS \"moduleId\", c.name, c.sort, c.manager_auth AS \"managerAuth\" "
            + "FROM knowledge_column c WHERE c.del_flag = '0' ORDER BY c.sort ASC, c.id ASC")
    List<Map<String, Object>> selectKnowledgeColumnList();

    /**
     * 20261104-chenweihua：新增，一次性查询全部栏目人权限，由调用方按 columnId 分组
     * 返回键：columnId（varchar）、userId、userName、userType（varchar，空串表示未设置，由服务层转数值）
     */
    @Select("SELECT u.column_id AS \"columnId\", u.user_id AS \"userId\", u.user_name AS \"userName\", "
            + "u.user_type AS \"userType\" FROM knowledge_column_user u")
    List<Map<String, Object>> selectAllKnowledgeColumnUsers();

    /**
     * 20261104-chenweihua：新增，查询未删除的知识库分类（按 sort、id 升序）
     * 不连表取栏目名：column_id 是 varchar 且允许为空串，与 knowledge_column.id（bigint）
     * 直接关联需要类型转换，空串行会触发 invalid input syntax，故栏目名由服务层
     * 用 selectKnowledgeColumnList 的结果在内存映射，分类行本身一律保留。
     * 返回键：id、columnId（原始 varchar，由服务层转 Long）、moduleId、name、sort、managerAuth
     */
    @Select("SELECT c.id, c.column_id AS \"columnId\", c.module_id AS \"moduleId\", c.name, c.sort, "
            + "c.manager_auth AS \"managerAuth\" "
            + "FROM knowledge_class c WHERE c.del_flag = '0' ORDER BY c.sort ASC, c.id ASC")
    List<Map<String, Object>> selectKnowledgeClassList();

    /**
     * 20261104-chenweihua：新增，一次性查询全部分类人权限，由调用方按 classId 分组
     * 返回键：classId（varchar）、userId、userName、userType（口径同栏目人权限）
     */
    @Select("SELECT u.class_id AS \"classId\", u.user_id AS \"userId\", u.user_name AS \"userName\", "
            + "u.user_type AS \"userType\" FROM knowledge_class_user u")
    List<Map<String, Object>> selectAllKnowledgeClassUsers();

    // ==================== 栏目主表 ====================

    /**
     * 20261104-chenweihua：新增，新增栏目（主键由服务层生成雪花ID，del_flag 固定 '0'）
     * manager_auth 库内是 varchar(7)，前端最多拼出 "1,2,3,4"（恰好 7 位）；
     * 超长时由 PostgreSQL 直接报错，服务层事务回滚、控制层返回失败，不会静默截断成脏数据。
     *
     * @return 受影响行数
     */
    @Insert("INSERT INTO knowledge_column (id, module_id, name, sort, manager_auth, "
            + "create_by, create_time, update_by, update_time, del_flag) "
            + "VALUES (#{id}, #{moduleId}, #{name}, #{sort}, #{managerAuth}, "
            + "#{operator}, #{now}, #{operator}, #{now}, '0')")
    int insertColumn(@Param("id") Long id, @Param("moduleId") String moduleId, @Param("name") String name,
                     @Param("sort") Integer sort, @Param("managerAuth") String managerAuth,
                     @Param("operator") String operator, @Param("now") LocalDateTime now);

    /**
     * 20261104-chenweihua：新增，更新栏目（只改业务列与更新人/时间，del_flag='0' 保证不会复活已删数据）
     *
     * @return 受影响行数，0 表示栏目不存在或已删除
     */
    @Update("UPDATE knowledge_column SET module_id = #{moduleId}, name = #{name}, sort = #{sort}, "
            + "manager_auth = #{managerAuth}, update_by = #{operator}, update_time = #{now} "
            + "WHERE id = #{id} AND del_flag = '0'")
    int updateColumn(@Param("id") Long id, @Param("moduleId") String moduleId, @Param("name") String name,
                     @Param("sort") Integer sort, @Param("managerAuth") String managerAuth,
                     @Param("operator") String operator, @Param("now") LocalDateTime now);

    /**
     * 20261104-chenweihua：新增，软删除栏目（del_flag='1' 并记录更新人/更新时间）
     * id 走 Long 参数，避免 PostgreSQL 下 bigint 与 varchar 参数比较报“operator does not exist”
     *
     * @return 受影响行数，0 表示栏目不存在
     */
    @Update("UPDATE knowledge_column SET del_flag = '1', update_by = #{operator}, update_time = #{now} "
            + "WHERE id = #{id} AND del_flag = '0'")
    int softDeleteColumn(@Param("id") Long id, @Param("operator") String operator, @Param("now") LocalDateTime now);

    // ==================== 栏目人权限 ====================

    /**
     * 20261104-chenweihua：新增，插入一条栏目人权限
     * 表内无审计列与 del_flag，user_type 以字符串落库（varchar(20)）；
     * id 由服务层生成，避开 knowledge_column_user_id_seq 序列与实际主键不同源的问题。
     *
     * @return 受影响行数
     */
    @Insert("INSERT INTO knowledge_column_user (id, column_id, user_id, user_name, user_type) "
            + "VALUES (#{id}, #{columnId}, #{userId}, #{userName}, #{userType})")
    int insertColumnUser(@Param("id") Long id, @Param("columnId") String columnId, @Param("userId") String userId,
                         @Param("userName") String userName, @Param("userType") String userType);

    /**
     * 20261104-chenweihua：新增，物理删除某栏目全部人权限
     * 表内没有 del_flag，覆盖式重建与随栏目删除只能物理删，语义与该表原有实现一致。
     *
     * @return 受影响行数
     */
    @Delete("DELETE FROM knowledge_column_user WHERE column_id = #{columnId}")
    int deleteColumnUsers(@Param("columnId") String columnId);

    // ==================== 分类主表 ====================

    /**
     * 20261104-chenweihua：新增，新增分类
     * column_id、module_id 在库里是 NOT NULL 的 varchar，前端未选择时由服务层落成空串。
     *
     * @return 受影响行数
     */
    @Insert("INSERT INTO knowledge_class (id, module_id, column_id, name, sort, manager_auth, "
            + "create_by, create_time, update_by, update_time, del_flag) "
            + "VALUES (#{id}, #{moduleId}, #{columnId}, #{name}, #{sort}, #{managerAuth}, "
            + "#{operator}, #{now}, #{operator}, #{now}, '0')")
    int insertClass(@Param("id") Long id, @Param("moduleId") String moduleId, @Param("columnId") String columnId,
                    @Param("name") String name, @Param("sort") Integer sort, @Param("managerAuth") String managerAuth,
                    @Param("operator") String operator, @Param("now") LocalDateTime now);

    /**
     * 20261104-chenweihua：新增，更新分类
     *
     * @return 受影响行数，0 表示分类不存在或已删除
     */
    @Update("UPDATE knowledge_class SET module_id = #{moduleId}, column_id = #{columnId}, name = #{name}, "
            + "sort = #{sort}, manager_auth = #{managerAuth}, update_by = #{operator}, update_time = #{now} "
            + "WHERE id = #{id} AND del_flag = '0'")
    int updateClass(@Param("id") Long id, @Param("moduleId") String moduleId, @Param("columnId") String columnId,
                    @Param("name") String name, @Param("sort") Integer sort, @Param("managerAuth") String managerAuth,
                    @Param("operator") String operator, @Param("now") LocalDateTime now);

    /**
     * 20261104-chenweihua：新增，软删除分类
     *
     * @return 受影响行数，0 表示分类不存在
     */
    @Update("UPDATE knowledge_class SET del_flag = '1', update_by = #{operator}, update_time = #{now} "
            + "WHERE id = #{id} AND del_flag = '0'")
    int softDeleteClass(@Param("id") Long id, @Param("operator") String operator, @Param("now") LocalDateTime now);

    // ==================== 分类人权限 ====================

    /**
     * 20261104-chenweihua：新增，插入一条分类人权限（列口径同栏目人权限）
     *
     * @return 受影响行数
     */
    @Insert("INSERT INTO knowledge_class_user (id, class_id, user_id, user_name, user_type) "
            + "VALUES (#{id}, #{classId}, #{userId}, #{userName}, #{userType})")
    int insertClassUser(@Param("id") Long id, @Param("classId") String classId, @Param("userId") String userId,
                        @Param("userName") String userName, @Param("userType") String userType);

    /**
     * 20261104-chenweihua：新增，物理删除某分类全部人权限
     *
     * @return 受影响行数
     */
    @Delete("DELETE FROM knowledge_class_user WHERE class_id = #{classId}")
    int deleteClassUsers(@Param("classId") String classId);
}
