package org.flowengine.im.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.im.domain.model.entity.ImGroupAnnouncement;
import org.flowengine.im.infrastructure.persistence.po.ImGroupAnnouncementPO;

/**
 * 群公告Mapper
 */
@Mapper
public interface ImGroupAnnouncementMapper extends BaseMapper<ImGroupAnnouncementPO> {
}
