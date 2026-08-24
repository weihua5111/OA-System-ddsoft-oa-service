package org.flowengine.admin.infrastructure.business.special.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.*;
import org.apache.ibatis.type.JdbcType;
import org.flowengine.admin.domain.model.business.special.entity.SpecialPO;
import org.flowengine.admin.domain.model.business.special.entity.SystemLoginConfigPO;

import java.util.List;

@Mapper
public interface SpecialMapper extends BaseMapper<SpecialPO> {

    // ==================== 服务专题 ====================

    @Select("<script>SELECT id, name, title, sub_title, synopsis, icon_url, cover_image, route_url, description, content, sort_order, status, view_count, like_count, study_count, label_one, label_two, label_tree, author, author_avatar, author_signature, follower_count, following_count, classify_code, enable_auth, auth_dept_ids, auth_user_ids, audit_status, audit_remark, create_by, create_time, update_by, update_time, del_flag, tenant_code FROM oa_service_special WHERE del_flag = '0' ORDER BY sort_order, create_time DESC</script>")
    List<SpecialPO> selectServiceSpecialAll();

    @Select("SELECT id, name, title, sub_title, synopsis, icon_url, cover_image, route_url, description, content, sort_order, status, view_count, like_count, study_count, label_one, label_two, label_tree, author, author_avatar, author_signature, follower_count, following_count, classify_code, enable_auth, auth_dept_ids, auth_user_ids, audit_status, audit_remark, create_by, create_time, update_by, update_time, del_flag, tenant_code FROM oa_service_special WHERE id = #{id} AND del_flag = '0'")
    SpecialPO selectServiceById(@Param("id") String id);

    @Insert("INSERT INTO oa_service_special (id, name, title, sub_title, synopsis, icon_url, cover_image, route_url, description, content, sort_order, status, view_count, like_count, study_count, label_one, label_two, label_tree, author, author_avatar, author_signature, follower_count, following_count, classify_code, enable_auth, auth_dept_ids, auth_user_ids, audit_status, audit_remark, create_by, create_time, update_by, update_time, del_flag, tenant_code) " +
            "VALUES (#{id}, #{name}, #{title}, #{subTitle}, #{synopsis}, #{iconUrl}, #{coverImage}, #{routeUrl}, #{description}, #{content}, #{sortOrder}, #{status}, #{viewCount}, #{likeCount}, #{studyCount}, #{labelOne}, #{labelTwo}, #{labelTree}, #{author}, #{authorAvatar}, #{authorSignature}, #{followerCount}, #{followingCount}, #{classifyCode}, #{enableAuth}, #{authDeptIds}, #{authUserIds}, #{auditStatus}, #{auditRemark}, #{createBy}, #{createTime}, #{updateBy}, #{updateTime}, #{delFlag}, #{tenantCode})")
    int insertServiceSpecial(SpecialPO special);

    @Update("UPDATE oa_service_special SET name = #{name}, title = #{title}, sub_title = #{subTitle}, synopsis = #{synopsis}, icon_url = #{iconUrl}, cover_image = #{coverImage}, route_url = #{routeUrl}, description = #{description}, content = #{content}, sort_order = #{sortOrder}, status = #{status}, view_count = #{viewCount}, like_count = #{likeCount}, study_count = #{studyCount}, label_one = #{labelOne}, label_two = #{labelTwo}, label_tree = #{labelTree}, author = #{author}, author_avatar = #{authorAvatar}, author_signature = #{authorSignature}, follower_count = #{followerCount}, following_count = #{followingCount}, classify_code = #{classifyCode}, enable_auth = #{enableAuth}, auth_dept_ids = #{authDeptIds}, auth_user_ids = #{authUserIds}, audit_status = #{auditStatus}, audit_remark = #{auditRemark}, update_by = #{updateBy}, update_time = #{updateTime} WHERE id = #{id}")
    int updateServiceSpecial(SpecialPO special);

    @Update("UPDATE oa_service_special SET del_flag = '1', update_by = #{updateBy}, update_time = #{updateTime} WHERE id = #{id}")
    int deleteServiceSpecial(@Param("id") String id, @Param("updateBy") String updateBy, @Param("updateTime") java.time.LocalDateTime updateTime);

    // ==================== 办事专题 ====================

    @Select("<script>SELECT id, name, title, sub_title, synopsis, icon_url, cover_image, route_url, description, content, sort_order, status, view_count, like_count, study_count, label_one, label_two, label_tree, author, author_avatar, author_signature, follower_count, following_count, classify_code, enable_auth, auth_dept_ids, auth_user_ids, audit_status, audit_remark, create_by, create_time, update_by, update_time, del_flag, tenant_code FROM oa_work_special WHERE del_flag = '0' ORDER BY sort_order, create_time DESC</script>")
    List<SpecialPO> selectWorkSpecialAll();

    @Select("SELECT id, name, title, sub_title, synopsis, icon_url, cover_image, route_url, description, content, sort_order, status, view_count, like_count, study_count, label_one, label_two, label_tree, author, author_avatar, author_signature, follower_count, following_count, classify_code, enable_auth, auth_dept_ids, auth_user_ids, audit_status, audit_remark, create_by, create_time, update_by, update_time, del_flag, tenant_code FROM oa_work_special WHERE id = #{id} AND del_flag = '0'")
    SpecialPO selectWorkById(@Param("id") String id);

    @Insert("INSERT INTO oa_work_special (id, name, title, sub_title, synopsis, icon_url, cover_image, route_url, description, content, sort_order, status, view_count, like_count, study_count, label_one, label_two, label_tree, author, author_avatar, author_signature, follower_count, following_count, classify_code, enable_auth, auth_dept_ids, auth_user_ids, audit_status, audit_remark, create_by, create_time, update_by, update_time, del_flag, tenant_code) " +
            "VALUES (#{id}, #{name}, #{title}, #{subTitle}, #{synopsis}, #{iconUrl}, #{coverImage}, #{routeUrl}, #{description}, #{content}, #{sortOrder}, #{status}, #{viewCount}, #{likeCount}, #{studyCount}, #{labelOne}, #{labelTwo}, #{labelTree}, #{author}, #{authorAvatar}, #{authorSignature}, #{followerCount}, #{followingCount}, #{classifyCode}, #{enableAuth}, #{authDeptIds}, #{authUserIds}, #{auditStatus}, #{auditRemark}, #{createBy}, #{createTime}, #{updateBy}, #{updateTime}, #{delFlag}, #{tenantCode})")
    int insertWorkSpecial(SpecialPO special);

    @Update("UPDATE oa_work_special SET name = #{name}, title = #{title}, sub_title = #{subTitle}, synopsis = #{synopsis}, icon_url = #{iconUrl}, cover_image = #{coverImage}, route_url = #{routeUrl}, description = #{description}, content = #{content}, sort_order = #{sortOrder}, status = #{status}, view_count = #{viewCount}, like_count = #{likeCount}, study_count = #{studyCount}, label_one = #{labelOne}, label_two = #{labelTwo}, label_tree = #{labelTree}, author = #{author}, author_avatar = #{authorAvatar}, author_signature = #{authorSignature}, follower_count = #{followerCount}, following_count = #{followingCount}, classify_code = #{classifyCode}, enable_auth = #{enableAuth}, auth_dept_ids = #{authDeptIds}, auth_user_ids = #{authUserIds}, audit_status = #{auditStatus}, audit_remark = #{auditRemark}, update_by = #{updateBy}, update_time = #{updateTime} WHERE id = #{id}")
    int updateWorkSpecial(SpecialPO special);

    @Update("UPDATE oa_work_special SET del_flag = '1', update_by = #{updateBy}, update_time = #{updateTime} WHERE id = #{id}")
    int deleteWorkSpecial(@Param("id") String id, @Param("updateBy") String updateBy, @Param("updateTime") java.time.LocalDateTime updateTime);

    // ==================== 应用专题 ====================

    @Select("<script>SELECT id, name, title, sub_title, synopsis, icon_url, cover_image, route_url, description, content, sort_order, status, view_count, like_count, study_count, label_one, label_two, label_tree, author, author_avatar, author_signature, follower_count, following_count, classify_code, enable_auth, auth_dept_ids, auth_user_ids, audit_status, audit_remark, create_by, create_time, update_by, update_time, del_flag, tenant_code FROM oa_app_special WHERE del_flag = '0' ORDER BY sort_order, create_time DESC</script>")
    List<SpecialPO> selectAppSpecialAll();

    @Select("SELECT id, name, title, sub_title, synopsis, icon_url, cover_image, route_url, description, content, sort_order, status, view_count, like_count, study_count, label_one, label_two, label_tree, author, author_avatar, author_signature, follower_count, following_count, classify_code, enable_auth, auth_dept_ids, auth_user_ids, audit_status, audit_remark, create_by, create_time, update_by, update_time, del_flag, tenant_code FROM oa_app_special WHERE id = #{id} AND del_flag = '0'")
    SpecialPO selectAppById(@Param("id") String id);

    @Insert("INSERT INTO oa_app_special (id, name, title, sub_title, synopsis, icon_url, cover_image, route_url, description, content, sort_order, status, view_count, like_count, study_count, label_one, label_two, label_tree, author, author_avatar, author_signature, follower_count, following_count, classify_code, enable_auth, auth_dept_ids, auth_user_ids, audit_status, audit_remark, create_by, create_time, update_by, update_time, del_flag, tenant_code) " +
            "VALUES (#{id}, #{name}, #{title}, #{subTitle}, #{synopsis}, #{iconUrl}, #{coverImage}, #{routeUrl}, #{description}, #{content}, #{sortOrder}, #{status}, #{viewCount}, #{likeCount}, #{studyCount}, #{labelOne}, #{labelTwo}, #{labelTree}, #{author}, #{authorAvatar}, #{authorSignature}, #{followerCount}, #{followingCount}, #{classifyCode}, #{enableAuth}, #{authDeptIds}, #{authUserIds}, #{auditStatus}, #{auditRemark}, #{createBy}, #{createTime}, #{updateBy}, #{updateTime}, #{delFlag}, #{tenantCode})")
    int insertAppSpecial(SpecialPO special);

    @Update("UPDATE oa_app_special SET name = #{name}, title = #{title}, sub_title = #{subTitle}, synopsis = #{synopsis}, icon_url = #{iconUrl}, cover_image = #{coverImage}, route_url = #{routeUrl}, description = #{description}, content = #{content}, sort_order = #{sortOrder}, status = #{status}, view_count = #{viewCount}, like_count = #{likeCount}, study_count = #{studyCount}, label_one = #{labelOne}, label_two = #{labelTwo}, label_tree = #{labelTree}, author = #{author}, author_avatar = #{authorAvatar}, author_signature = #{authorSignature}, follower_count = #{followerCount}, following_count = #{followingCount}, classify_code = #{classifyCode}, enable_auth = #{enableAuth}, auth_dept_ids = #{authDeptIds}, auth_user_ids = #{authUserIds}, audit_status = #{auditStatus}, audit_remark = #{auditRemark}, update_by = #{updateBy}, update_time = #{updateTime} WHERE id = #{id}")
    int updateAppSpecial(SpecialPO special);

    @Update("UPDATE oa_app_special SET del_flag = '1', update_by = #{updateBy}, update_time = #{updateTime} WHERE id = #{id}")
    int deleteAppSpecial(@Param("id") String id, @Param("updateBy") String updateBy, @Param("updateTime") java.time.LocalDateTime updateTime);

    // ==================== SystemLoginConfig（登录配置） ====================

    @Select("SELECT id, system_id, config_key, config_value, config_type, sort_order, status, create_by, create_time, update_by, update_time, del_flag, tenant_code FROM oa_system_login_config WHERE del_flag = '0' AND system_id = #{systemId} AND config_type = #{configType} ORDER BY sort_order")
    List<SystemLoginConfigPO> selectBySystemIdAndType(@Param("systemId") String systemId, @Param("configType") String configType);

    @Select("SELECT id, system_id, config_key, config_value, config_type, sort_order, status, create_by, create_time, update_by, update_time, del_flag, tenant_code FROM oa_system_login_config WHERE del_flag = '0' AND system_id = #{systemId} ORDER BY sort_order")
    List<SystemLoginConfigPO> selectBySystemId(@Param("systemId") String systemId);

    @Select("SELECT id, system_id, config_key, config_value, config_type, sort_order, status, create_by, create_time, update_by, update_time, del_flag, tenant_code FROM oa_system_login_config WHERE id = #{id} AND del_flag = '0'")
    SystemLoginConfigPO selectLoginConfigById(@Param("id") String id);
}
