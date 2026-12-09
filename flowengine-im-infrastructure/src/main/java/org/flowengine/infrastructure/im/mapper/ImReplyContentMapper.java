package org.flowengine.infrastructure.im.mapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import org.flowengine.infrastructure.im.po.ImReplyContentPO;

@Mapper
public interface ImReplyContentMapper extends BaseMapper<ImReplyContentPO> {

    java.util.List<ImReplyContentPO> selectList(QueryWrapper<ImReplyContentPO> wrapper);

    @Update("UPDATE im_reply_content SET is_hotspot = 1 WHERE id = #{targetId}")
    void markAsHotspot(@Param("targetId") String targetId);
}
