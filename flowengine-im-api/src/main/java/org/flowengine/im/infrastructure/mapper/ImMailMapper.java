package org.flowengine.im.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Update;
import org.apache.ibatis.annotations.Param;
import org.flowengine.im.domain.model.entity.ImMail;

import java.util.List;

/**
 * IM邮件 Mapper接口
 *
 * @author 陈伟华
 */
@Mapper
public interface ImMailMapper extends BaseMapper<ImMail> {

    @Select("SELECT * FROM im_mail ORDER BY create_time DESC")
    List<ImMail> selectAll();

    @Select("SELECT * FROM im_mail WHERE id = #{id}")
    ImMail selectById(@Param("id") Long id);

    @Insert("INSERT INTO im_mail (subject, content, from_id, to_id, is_read, is_starred, send_time, create_time) " +
            "VALUES (#{subject}, #{content}, #{fromId}, #{toId}, #{isRead}, #{isStarred}, #{sendTime}, #{createTime})")
    int insert(ImMail mail);

    @Update("UPDATE im_mail SET subject = #{subject}, content = #{content}, is_read = #{isRead}, " +
            "is_starred = #{isStarred} WHERE id = #{id}")
    int updateById(ImMail mail);

    @Delete("DELETE FROM im_mail WHERE id = #{id}")
    int deleteById(@Param("id") Long id);
}
