package org.flowengine.answer.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.answer.infrastructure.persistence.QaTagPO;

/**
 * 问答标签 Mapper。
 * 20261126-chenweihua：条件查询全走 LambdaQueryWrapper，无 XML；
 * insertIgnore 走 ON CONFLICT DO NOTHING——并发「按名找或建」不再撞 uk_qa_tag_name 报 500。
 */
@Mapper
public interface QaTagMapper extends BaseMapper<QaTagPO> {

    @Insert("INSERT INTO qa_tag (id, name, use_count, del_flag, create_by, create_time) "
            + "VALUES (#{id}, #{name}, #{useCount}, #{delFlag}, #{createBy}, #{createTime}) "
            + "ON CONFLICT DO NOTHING")
    int insertIgnore(QaTagPO po);
}
