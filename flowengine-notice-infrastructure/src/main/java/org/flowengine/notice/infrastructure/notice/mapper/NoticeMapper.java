package org.flowengine.notice.infrastructure.notice.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.notice.domain.model.notice.aggregate.Notice;

/**
 * 通知公告 Mapper（DDD Infrastructure 层）
 * <p>
 * 操作 notice_announcement 表，对应 Notice 聚合根。
 * 基于 MyBatis-Plus BaseMapper 提供标准 CRUD。
 *
 * @author 陈伟华
 * @date 2026-04-13
 */
public interface NoticeMapper extends BaseMapper<Notice> {

    /** 根据 title 查询（用于查重） */
    @Select("SELECT * FROM notice_announcement WHERE notice_title = #{noticeTitle} AND del_flag = '0' LIMIT 1")
    Notice selectByTitle(@Param("noticeTitle") String noticeTitle);

    /** 根据 type 查询列表 */
    @Select("SELECT * FROM notice_announcement WHERE notice_type = #{noticeType} AND del_flag = '0' ORDER BY create_time DESC")
    java.util.List<Notice> selectByNoticeType(@Param("noticeType") String noticeType);

    /** 根据 category 查询列表 */
    @Select("SELECT * FROM notice_announcement WHERE category_code = #{categoryCode} AND del_flag = '0' ORDER BY create_time DESC")
    java.util.List<Notice> selectByCategoryCode(@Param("categoryCode") String categoryCode);

    /** 根据 author 查询列表 */
    @Select("SELECT * FROM notice_announcement WHERE author_id = #{authorId} AND del_flag = '0' ORDER BY create_time DESC")
    java.util.List<Notice> selectByAuthorId(@Param("authorId") Long authorId);

    /** 查询已发布公告（带过期时间过滤） */
    @Select("<script>SELECT * FROM notice_announcement WHERE status = '1' AND del_flag = '0' " +
            "AND (invalid_time IS NULL OR invalid_time > #{beforeTime}) " +
            "ORDER BY is_top DESC, publish_time DESC LIMIT #{limit}</script>")
    java.util.List<Notice> selectPublished(@Param("beforeTime") java.time.LocalDateTime beforeTime, @Param("limit") int limit);

    /** 查询即将过期的公告（status='1'已发布，invalid_time在[now, expireTime]区间，按过期时间升序） */
    @Select("<script>SELECT * FROM notice_announcement WHERE status = '1' AND del_flag = '0' " +
            "AND invalid_time IS NOT NULL AND invalid_time &gt;= #{now} AND invalid_time &lt;= #{expireTime} " +
            "ORDER BY invalid_time ASC LIMIT #{limit}</script>")
    java.util.List<Notice> selectExpiring(@Param("now") java.time.LocalDateTime now, @Param("expireTime") java.time.LocalDateTime expireTime, @Param("limit") int limit);

    /** 查询置顶公告 */
    @Select("SELECT * FROM notice_announcement WHERE status = '1' AND is_top = '1' AND del_flag = '0' " +
            "ORDER BY publish_time DESC LIMIT #{limit}")
    java.util.List<Notice> selectTopNotices(@Param("limit") int limit);

    /** 查询推荐公告 */
    @Select("SELECT * FROM notice_announcement WHERE status = '1' AND is_recommend = '1' AND del_flag = '0' " +
            "ORDER BY publish_time DESC LIMIT #{limit}")
    java.util.List<Notice> selectRecommendNotices(@Param("limit") int limit);

    /** 搜索公告（关键词 + 类型 + 分页） */
    @Select("<script>SELECT * FROM notice_announcement WHERE del_flag = '0' " +
            "<if test='keyword != null and keyword != \"\"'>AND notice_title ILIKE '%' || #{keyword} || '%'</if> " +
            "<if test='noticeType != null and noticeType != \"\"'>AND notice_type = #{noticeType}</if> " +
            "ORDER BY create_time DESC LIMIT #{pageSize} OFFSET #{offset}</script>")
    java.util.List<Notice> search(@Param("keyword") String keyword,
                                  @Param("noticeType") String noticeType,
                                  @Param("offset") int offset,
                                  @Param("pageSize") int pageSize);

    /** 浏览量递增 */
    @Update("UPDATE notice_announcement SET view_count = view_count + 1 WHERE notice_id = #{noticeId}")
    void incrementViewCount(@Param("noticeId") String noticeId);

    /** 统计公告数量（按类型） */
    @Select("SELECT COUNT(*) FROM notice_announcement WHERE notice_type = #{noticeType} AND del_flag = '0'")
    long countByNoticeType(@Param("noticeType") String noticeType);

    /** 统计公告数量（按作者） */
    @Select("SELECT COUNT(*) FROM notice_announcement WHERE author_id = #{authorId} AND del_flag = '0'")
    long countByAuthorId(@Param("authorId") Long authorId);

    /** 检查标题是否存在 */
    @Select("SELECT COUNT(*) > 0 FROM notice_announcement WHERE notice_title = #{noticeTitle} AND del_flag = '0'")
    boolean existsByTitle(@Param("noticeTitle") String noticeTitle);

    /** 分页查询（类型 + 状态） */
    @Select("<script>SELECT * FROM notice_announcement WHERE del_flag = '0' " +
            "<if test='noticeType != null and noticeType != \"\"'>AND notice_type = #{noticeType}</if> " +
            "<if test='status != null and status != \"\"'>AND status = #{status}</if> " +
            "ORDER BY create_time DESC LIMIT #{pageSize} OFFSET #{offset}</script>")
    java.util.List<Notice> selectByPage(@Param("noticeType") String noticeType,
                                       @Param("status") String status,
                                       @Param("offset") int offset,
                                       @Param("pageSize") int pageSize);

    /** 统计条件数量 */
    @Select("<script>SELECT COUNT(*) FROM notice_announcement WHERE del_flag = '0' " +
            "<if test='noticeType != null and noticeType != \"\"'>AND notice_type = #{noticeType}</if> " +
            "<if test='status != null and status != \"\"'>AND status = #{status}</if></script>")
    long countByConditions(@Param("noticeType") String noticeType, @Param("status") String status);
}