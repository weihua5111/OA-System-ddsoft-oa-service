package org.flowengine.answer.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.answer.infrastructure.persistence.QaCollectPO;

/**
 * 收藏 Mapper。
 * 20261126-chenweihua：条件查询全走 LambdaQueryWrapper，无 XML；
 * insertIgnore 走 ON CONFLICT DO NOTHING 做并发幂等收藏。
 */
@Mapper
public interface QaCollectMapper extends BaseMapper<QaCollectPO> {

    @Insert("INSERT INTO qa_collect (id, user_id, question_id, del_flag, create_by, create_time) "
            + "VALUES (#{id}, #{userId}, #{questionId}, #{delFlag}, #{createBy}, #{createTime}) "
            + "ON CONFLICT DO NOTHING")
    int insertIgnore(QaCollectPO po);
}
