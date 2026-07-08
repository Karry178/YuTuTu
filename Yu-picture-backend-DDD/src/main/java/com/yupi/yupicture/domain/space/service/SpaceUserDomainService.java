package com.yupi.yupicture.domain.space.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.IService;
import com.yupi.yupicture.domain.space.entity.SpaceUser;
import com.yupi.yupicture.interfaces.dto.spaceuser.SpaceUserQueryRequest;

/**
 * @author 17832
 * @description 针对表【space_user(空间用户关联)】的数据库操作Service
 * @createDate 2026-01-05 21:42:09
 */
public interface SpaceUserDomainService {

    // 【DDD】把领域服务里面重构后不再使用的方法全删除

    /**
     * 校验空间成员
     * 【DDD】该方法也放在应用服务层实现
     *
     * @param spaceUser
     * @param add
     */
    // void validSpaceUser(SpaceUser spaceUser, boolean add);


    /**
     * 获取查询对象
     *
     * @param spaceUserQueryRequest
     * @return
     */
    QueryWrapper<SpaceUser> getQueryWrapper(SpaceUserQueryRequest spaceUserQueryRequest);


    SpaceUser getById(Long id);


    boolean removeById(Long id);

    boolean updateById(SpaceUser spaceUser);
}
