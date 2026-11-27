package org.flowengine.answer.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.answer.infrastructure.persistence.QaLikePO;

/**
 * 点赞 Mapper。
 * 20261126-chenweihua：条件查询全走 LambdaQueryWrapper，无 XML；
 * insertIgnore 走 PostgreSQL ON CONFLICT DO NOTHING——并发重复点赞在单条语句内原子幂等，
 * 避免 exists 后插入撞唯一索引导致整个事务进入 aborted 状态（接口 500）。
 */
@Mapper
public interface QaLikeMapper extends BaseMapper<QaLikePO> {

    @Insert("INSERT INTO qa_like (id, user_id, target_type, target_id, del_flag, create_by, create_time) "
            + "VALUES (#{id}, #{userId}, #{targetType}, #{targetId}, #{delFlag}, #{createBy}, #{createTime}) "
            + "ON CONFLICT DO NOTHING")
    int insertIgnore(QaLikePO po);
}
