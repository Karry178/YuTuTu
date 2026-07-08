package com.yupi.yupicture.application.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.ObjectUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.yupi.yupicture.application.service.SpaceApplicationService;
import com.yupi.yupicture.domain.space.service.SpaceUserDomainService;
import com.yupi.yupicture.infrastructure.common.DeleteRequest;
import com.yupi.yupicture.infrastructure.exception.BusinessException;
import com.yupi.yupicture.infrastructure.exception.ErrorCode;
import com.yupi.yupicture.infrastructure.exception.ThrowUtils;
import com.yupi.yupicture.interfaces.dto.spaceuser.SpaceUserAddRequest;
import com.yupi.yupicture.interfaces.dto.spaceuser.SpaceUserEditRequest;
import com.yupi.yupicture.interfaces.dto.spaceuser.SpaceUserQueryRequest;
import com.yupi.yupicture.domain.space.entity.Space;
import com.yupi.yupicture.domain.space.entity.SpaceUser;
import com.yupi.yupicture.domain.user.entity.User;
import com.yupi.yupicture.domain.space.valueobject.SpaceRoleEnum;
import com.yupi.yupicture.interfaces.vo.space.SpaceUserVO;
import com.yupi.yupicture.interfaces.vo.space.SpaceVO;
import com.yupi.yupicture.interfaces.vo.user.UserVO;
import com.yupi.yupicture.application.service.SpaceUserApplicationService;
import com.yupi.yupicture.infrastructure.mapper.SpaceUserMapper;
import com.yupi.yupicture.application.service.UserApplicationService;
import org.springframework.beans.BeanUtils;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * @author 17832
 * @description 针对表【space_user(空间用户关联)】的数据库操作Service实现
 * @createDate 2026-01-05 21:42:09
 */
@Service
public class SpaceUserApplicationServiceImpl extends ServiceImpl<SpaceUserMapper, SpaceUser>
        implements SpaceUserApplicationService {

    @Resource
    private UserApplicationService userApplicationService;

    @Resource
    @Lazy // 目的：让此注解延迟加载，不然会造成 SpaceApplicationServiceImpl 和 SpaceUserApplicationServiceImpl 循环依赖问题！
    private SpaceApplicationService spaceApplicationService;

    // 【DDD】引入SpaceUser的领域服务
    @Resource
    private SpaceUserDomainService spaceUserDomainService;


    /**
     * 创建空间成员
     * -> 【DDD】方法中未调用其余服务，可以直接下沉到领域服务中
     *
     * @param spaceUserAddRequest
     * @return
     */
    @Override
    public long addSpaceUser(SpaceUserAddRequest spaceUserAddRequest) {
        // 1.参数校验
        ThrowUtils.throwIf(spaceUserAddRequest == null, ErrorCode.PARAMS_ERROR);
        // 2.创建空间用户后复制新增用户的参数到spaceUser，然后校验
        SpaceUser spaceUser = new SpaceUser();
        BeanUtils.copyProperties(spaceUserAddRequest, spaceUser);
            // 【DDD】不止是调用了其余服务的方法不能下沉到领域服务中，调用了[调用其余服务的方法]的方法也不能下沉！！
            // validSpaceUser明显调用了其余服务了，因此本方法依旧不能下沉！
        validSpaceUser(spaceUser, true);
        // 3.【重要】数据库操作
        boolean result = this.save(spaceUser);// 直接用自带的save方法即可
        ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR);
        return spaceUser.getId();

        // -> 【DDD】下沉到领域服务中 [不能下沉]
        // return spaceUserDomainService.addSpaceUser(spaceUserAddRequest);
    }


    /**
     * 校验空间成员
     * -> 【DDD】因为该方法调用了userApplicationService、spaceApplicationService，因此不能下沉到领域服务
     *
     * @param spaceUser
     * @param add
     */
    @Override
    public void validSpaceUser(SpaceUser spaceUser, boolean add) {
        // 1.参数校验
        ThrowUtils.throwIf(spaceUser == null, ErrorCode.PARAMS_ERROR);
        // 2.创建时，空间id和用户id必填
        Long spaceId = spaceUser.getSpaceId();
        Long userId = spaceUser.getUserId();
        if (add) {
            ThrowUtils.throwIf(ObjectUtil.hasEmpty(spaceId, userId), ErrorCode.PARAMS_ERROR);
            // 如果俩参数都存在，就拿到对应的user，再检查这个userId对应的user是否存在
	        User user = userApplicationService.getUserById(userId);
            ThrowUtils.throwIf(user == null, ErrorCode.NOT_FOUND_ERROR, "用户不存在");
            // 同理，再检查空间是否存在
            Space space = spaceApplicationService.getById(spaceId);
            ThrowUtils.throwIf(space == null, ErrorCode.NOT_FOUND_ERROR, "空间不存在");
        }

        // 3.校验空间角色是否存在,从枚举值中校验
        String spaceRole = spaceUser.getSpaceRole();
        SpaceRoleEnum spaceRoleEnum = SpaceRoleEnum.getEnumByValue(spaceRole);
        if (spaceRole != null && spaceRoleEnum == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "空间角色不存在");
        }
    }


    /**
     * 获取空间成员包装类 (单条)
     *
     * @param spaceUser
     * @param request
     * @return
     */
    @Override
    public SpaceUserVO getSpaceUserVO(SpaceUser spaceUser, HttpServletRequest request) {
        // 1.把对象类转为封装类，调用objToVo方法
        SpaceUserVO spaceUserVO = SpaceUserVO.objToVo(spaceUser);
        // 2.关联查询用户信息
        Long userId = spaceUser.getUserId();
        if (userId != null && userId > 0) {
            // userId存在，则根据userId拿到user，再转为封装类VO，并设置值到spaceUserVO中
	        User user = userApplicationService.getUserById(userId);
	        UserVO userVO = userApplicationService.getUserVO(user);
            spaceUserVO.setUser(userVO);
        }

        // 3.同理，根据空间Id查空间，设置到封装类中
        Long spaceId = spaceUser.getSpaceId();
        if (spaceId != null && spaceId > 0) {
            Space space = spaceApplicationService.getById(spaceId);
            SpaceVO spaceVO = spaceApplicationService.getSpaceVO(space, request);
            spaceUserVO.setSpace(spaceVO);
        }
        return spaceUserVO;
    }


    /**
     * 获取空间成员包装类 （列表）
     *
     * @param spaceUserList
     * @return
     */
    @Override
    public List<SpaceUserVO> getSpaceUserVOList(List<SpaceUser> spaceUserList) {
        // 1.参数校验：判断输入列表是否为空
        if (CollUtil.isEmpty(spaceUserList)) {
            return Collections.emptyList();
        }
        // 对象列表 转为 封装对象列表
        List<SpaceUserVO> spaceUserVOList = spaceUserList.stream()
                .map(SpaceUserVO::objToVo)
                .collect(Collectors.toList());
        // 2.收集需要关联查询的用户ID和空间ID（stream流收集为set集合）
        Set<Long> userIdSet = spaceUserList.stream().map(SpaceUser::getUserId).collect(Collectors.toSet());
        Set<Long> spaceIdSet = spaceUserList.stream().map(SpaceUser::getSpaceId).collect(Collectors.toSet());
        // 3.批量查询用户和空间
        // 根据userIdSet批量查用户，并按照userId分组
	    Map<Long, List<User>> userIdUserListMap = userApplicationService.listByIds(userIdSet).stream()
                .collect(Collectors.groupingBy(User::getId));
        // 根据spaceIdSet批量查用户，并按照spaceId分组
        Map<Long, List<Space>> spaceIdSpaceListMap = spaceApplicationService.listByIds(spaceIdSet).stream()
                .collect(Collectors.groupingBy(Space::getId));
        // 4.填充SpaceUserVO的用户和空间信息
        // 用forEach
        spaceUserVOList.forEach(spaceUserVO -> {
            // 从VO类获取对应的userId和spaceId
            Long userId = spaceUserVO.getUserId();
            Long spaceId = spaceUserVO.getSpaceId();
            // 填充用户信息,先定义一个空user，如果分组后的列表有userId字段，就
            User user = null;
            if (userIdUserListMap.containsKey(userId)) {
                user = userIdUserListMap.get(userId).get(0);
            }
            // 从userService拿到userVO后设置到spaceUserVO中
	        spaceUserVO.setUser(userApplicationService.getUserVO(user));

            // 同理，对空间信息也相同操作
            Space space = null;
            if (spaceIdSpaceListMap.containsKey(spaceId)) {
                space = spaceIdSpaceListMap.get(spaceId).get(0);
            }
            spaceUserVO.setSpace(SpaceVO.objToVo(space));
        });
        return spaceUserVOList;
    }


    /**
     * 获取查询对象
     * -> 【DDD】该服务里面仅此方法可以下沉到领域服务，其余均调用了别的服务
     *
     * @param spaceUserQueryRequest
     * @return
     */
    @Override
    public QueryWrapper<SpaceUser> getQueryWrapper(SpaceUserQueryRequest spaceUserQueryRequest) {
        // 【DDD】下沉到领域服务
        return spaceUserDomainService.getQueryWrapper(spaceUserQueryRequest);
    }


    /**
     * 【DDD】从SpaceUserController中提取出的方法
     *
     * @param deleteRequest
     * @return
     */
    @Override
    public boolean deleteSpaceUser(DeleteRequest deleteRequest) {

        // 从deleteRequest拿到id后判断其原来是否存在
        Long id = deleteRequest.getId();
        SpaceUser oldSpaceUser = spaceUserDomainService.getById(id);
        ThrowUtils.throwIf(oldSpaceUser == null, ErrorCode.NOT_FOUND_ERROR);
        // 然后操作数据库
        boolean result = spaceUserDomainService.removeById(id);
        ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR);
        return true;
    }


    @Override
    public SpaceUser getSpaceUser(SpaceUserQueryRequest spaceUserQueryRequest) {
        // 拿到对应的userId和spaceId
        Long spaceId = spaceUserQueryRequest.getSpaceId();
        Long userId = spaceUserQueryRequest.getUserId();
        ThrowUtils.throwIf(ObjUtil.hasEmpty(spaceId, userId), ErrorCode.PARAMS_ERROR);

        // 2.查询数据库,直接用当前ServiceImpl继承的getOne获取一条数据
        return this.getOne(spaceUserDomainService.getQueryWrapper(spaceUserQueryRequest));
    }


    @Override
    public boolean editSpaceUser(SpaceUserEditRequest spaceUserEditRequest, SpaceUser spaceUser) {
        // 【DDD】从SpaceUserController层对应方法拿来的

        // 3.对新赋值的spaceUser数据校验
        this.validSpaceUser(spaceUser, false);
        // 判断其是否存在(用拿到的id判断)
        Long id = spaceUserEditRequest.getId();
        SpaceUser oldSpaceUser = spaceUserDomainService.getById(id);
        ThrowUtils.throwIf(oldSpaceUser == null, ErrorCode.NOT_FOUND_ERROR);

        // 4.最后操作数据库，修改数据
	    return spaceUserDomainService.updateById(spaceUser);
    }
}




