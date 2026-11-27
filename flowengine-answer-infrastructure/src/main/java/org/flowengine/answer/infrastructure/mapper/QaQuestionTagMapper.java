package org.flowengine.answer.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.answer.infrastructure.persistence.QaQuestionTagPO;

/**
 * 问题-标签关联 Mapper。
 * 20261126-chenweihua：条件查询全走 LambdaQueryWrapper，无 XML；
 * insertIgnore 走 ON CONFLICT DO NOTHING，并发编辑同一问题的标签不再撞局部唯一索引。
 */
@Mapper
public interface QaQuestionTagMapper extends BaseMapper<QaQuestionTagPO> {

    @Insert("INSERT INTO qa_question_tag (id, question_id, tag_id, del_flag, create_by, create_time) "
            + "VALUES (#{id}, #{questionId}, #{tagId}, #{delFlag}, #{createBy}, #{createTime}) "
            + "ON CONFLICT DO NOTHING")
    int insertIgnore(QaQuestionTagPO po);
}
