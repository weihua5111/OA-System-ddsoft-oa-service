package org.flowengine.meeting.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.meeting.domain.model.meeting.entity.SignIn;
import org.flowengine.meeting.domain.model.meeting.repository.SignInRepository;
import org.flowengine.meeting.infrastructure.mapper.SignInMapper;
import org.flowengine.meeting.infrastructure.persistence.SignInPO;
import org.springframework.stereotype.Repository;

import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

/**
 * SignIn 仓储实现。
 */
@Repository
@RequiredArgsConstructor
public class SignInRepositoryImpl implements SignInRepository {

    private final SignInMapper mapper;

    @Override
    public SignIn save(SignIn entity) {
        SignInPO po = toPO(entity);
        if (po.getId() == null) {
            mapper.insert(po);
        } else {
            mapper.updateById(po);
        }
        entity.setId(po.getId());
        return entity;
    }

    @Override
    public List<SignIn> findByMeetingId(Long meetingId) {
        return mapper.selectList(new LambdaQueryWrapper<SignInPO>()
                .eq(SignInPO::getMeetingId, meetingId).eq(SignInPO::getDelFlag, "0")
                .orderByAsc(SignInPO::getCreateTime)).stream().map(this::toDomain).toList();
    }

    @Override
    public Optional<SignIn> findByMeetingIdAndName(Long meetingId, String name) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<SignInPO>()
                .eq(SignInPO::getMeetingId, meetingId).eq(SignInPO::getName, name)
                .eq(SignInPO::getDelFlag, "0").last("LIMIT 1"))).map(this::toDomain);
    }

    @Override
    public long countAll() {
        return mapper.selectCount(new LambdaQueryWrapper<SignInPO>().eq(SignInPO::getDelFlag, "0"));
    }


    private SignIn toDomain(SignInPO po) {
        SignIn signIn = new SignIn();
        signIn.setId(po.getId());
        signIn.setMeetingId(po.getMeetingId());
        signIn.setName(po.getName());
        signIn.setDept(po.getDept());
        signIn.setSigninTime(po.getSigninTime());
        signIn.setType(po.getType());
        signIn.setTenantId(po.getTenantId());
        signIn.setDelFlag(po.getDelFlag());
        signIn.setCreateBy(po.getCreateBy());
        signIn.setCreateTime(po.getCreateTime());
        signIn.setUpdateBy(po.getUpdateBy());
        signIn.setUpdateTime(po.getUpdateTime());
        return signIn;
    }

    private SignInPO toPO(SignIn signIn) {
        SignInPO po = new SignInPO();
        po.setId(signIn.getId());
        po.setMeetingId(signIn.getMeetingId());
        po.setName(signIn.getName());
        po.setDept(signIn.getDept());
        po.setSigninTime(signIn.getSigninTime());
        po.setType(signIn.getType());
        po.setDelFlag(signIn.getDelFlag() == null ? "0" : signIn.getDelFlag());
        return po;
    }
}
