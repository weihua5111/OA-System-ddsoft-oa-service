package org.flowengine.im.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.im.domain.model.entity.ImGroupAnnouncement;

/**
 * 群公告Mapper
 * @author 陈伟华
 */
@Mapper
public interface ImGroupAnnouncementMapper extends BaseMapper<ImGroupAnnouncement> {
}
