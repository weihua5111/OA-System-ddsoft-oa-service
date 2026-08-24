package org.flowengine.app.web.service;

import org.flowengine.app.web.domain.bo.NewtabTopicBo;
import org.flowengine.app.web.domain.entity.NewtabTopic;
import org.flowengine.app.web.domain.vo.NewtabTopicVo;
import com.baomidou.mybatisplus.spring.service.IService;
import java.util.List;

/**
 * 新标签页专题Service接口
 */
public interface INewtabTopicService extends IService<NewtabTopic> {

    Long createTopic(NewtabTopicBo bo);
    boolean updateTopic(NewtabTopicBo bo);
    boolean deleteTopic(Long id);
    NewtabTopicVo getTopicById(Long id);
    List<NewtabTopicVo> queryPage(NewtabTopicBo bo);
    List<NewtabTopicVo> queryList(String keyword);
}
